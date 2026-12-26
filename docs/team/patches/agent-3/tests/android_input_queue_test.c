#define _POSIX_C_SOURCE 200809L
#include "android_input_queue.h"

#include <assert.h>
#include <pthread.h>
#include <stdatomic.h>
#include <stdio.h>
#include <stdlib.h>
#include <time.h>

#define PRODUCERS 4
#define EVENTS_PER_PRODUCER 1000
#define FIFO_EVENTS 4096

static int fifo_values[FIFO_EVENTS];
static size_t fifo_count;
static int per_producer_next[PRODUCERS];
static size_t concurrent_count;
static atomic_int waiter_started;
static atomic_int waiter_done;
static atomic_int callback_count;
static int discarded_payloads;

static void collect_fifo(input_event_t *event)
{
    assert(fifo_count < FIFO_EVENTS);
    fifo_values[fifo_count++] = event->k.code;
}

static void collect_concurrent(input_event_t *event)
{
    const int producer = event->k.glfw_code;
    assert(producer >= 0 && producer < PRODUCERS);
    assert(event->k.code == per_producer_next[producer]);
    ++per_producer_next[producer];
    ++concurrent_count;
}

static void collect_count(input_event_t *event)
{
    (void) event;
    atomic_fetch_add(&callback_count, 1);
}

static void sleep_ms(long milliseconds)
{
    struct timespec delay = {
        .tv_sec = milliseconds / 1000,
        .tv_nsec = (milliseconds % 1000) * 1000000L
    };
    nanosleep(&delay, NULL);
}

typedef struct {
    queue_top_t *queue;
    int producer;
} producer_args_t;

static void *producer_thread(void *opaque)
{
    producer_args_t *args = opaque;
    for (int i = 0; i < EVENTS_PER_PRODUCER; ++i)
    {
        input_event_t event = {0};
        event.k.glfw_code = args->producer;
        event.k.code = i;
        assert(_input_queue_push(args->queue, &event));
    }
    return NULL;
}

static void *wait_thread(void *opaque)
{
    queue_top_t *queue = opaque;
    atomic_store(&waiter_started, 1);
    _input_queue_wait(queue, collect_count);
    atomic_store(&waiter_done, 1);
    return NULL;
}

static void discard_owned_payload(input_event_t *event)
{
    if (event->type == 42 && event->u.codepoints != NULL)
    {
        free(event->u.codepoints);
        event->u.codepoints = NULL;
        ++discarded_payloads;
    }
}

static void test_destroy_discards_pending_payloads(void)
{
    queue_top_t queue;
    assert(_input_queue_init(&queue));
    input_event_t event = {0};
    event.type = 42;
    event.u.length = 3;
    event.u.codepoints = malloc(3 * sizeof(*event.u.codepoints));
    assert(event.u.codepoints != NULL);
    discarded_payloads = 0;
    assert(_input_queue_push(&queue, &event));
    _input_queue_destroy(&queue, discard_owned_payload);
    assert(discarded_payloads == 1);
}

static void test_fifo_and_growth(void)
{
    queue_top_t queue;
    assert(_input_queue_init(&queue));
    for (int i = 0; i < FIFO_EVENTS; ++i)
    {
        input_event_t event = {0};
        event.k.code = i;
        assert(_input_queue_push(&queue, &event));
    }
    assert(queue.capacity >= FIFO_EVENTS);
    _input_queue_dequeue(&queue, collect_fifo);
    assert(fifo_count == FIFO_EVENTS);
    for (int i = 0; i < FIFO_EVENTS; ++i)
        assert(fifo_values[i] == i);
    _input_queue_destroy(&queue, NULL);
}

static void test_capacity_limit_rejects_overflow(void)
{
    queue_top_t queue;
    assert(_input_queue_init(&queue));
    atomic_store(&callback_count, 0);

    input_event_t event = {0};
    for (size_t i = 0; i < INPUT_QUEUE_MAX_CAPACITY; ++i)
    {
        event.k.code = (int32_t) i;
        assert(_input_queue_push(&queue, &event));
    }

    assert(queue.capacity == INPUT_QUEUE_MAX_CAPACITY);
    assert(queue.count == INPUT_QUEUE_MAX_CAPACITY);
    assert(!_input_queue_push(&queue, &event));

    _input_queue_dequeue(&queue, collect_count);
    assert(atomic_load(&callback_count) == (int) INPUT_QUEUE_MAX_CAPACITY);
    _input_queue_destroy(&queue, NULL);
}

static void test_concurrent_producers_preserve_each_fifo(void)
{
    queue_top_t queue;
    pthread_t threads[PRODUCERS];
    producer_args_t args[PRODUCERS];
    assert(_input_queue_init(&queue));

    for (int i = 0; i < PRODUCERS; ++i)
    {
        args[i].queue = &queue;
        args[i].producer = i;
        assert(pthread_create(&threads[i], NULL, producer_thread, &args[i]) == 0);
    }
    for (int i = 0; i < PRODUCERS; ++i)
        assert(pthread_join(threads[i], NULL) == 0);

    _input_queue_dequeue(&queue, collect_concurrent);
    assert(concurrent_count == (size_t) PRODUCERS * EVENTS_PER_PRODUCER);
    for (int i = 0; i < PRODUCERS; ++i)
        assert(per_producer_next[i] == EVENTS_PER_PRODUCER);
    _input_queue_destroy(&queue);
}

static void test_push_wakes_waiter(void)
{
    queue_top_t queue;
    pthread_t thread;
    assert(_input_queue_init(&queue));
    atomic_store(&waiter_started, 0);
    atomic_store(&waiter_done, 0);
    atomic_store(&callback_count, 0);
    assert(pthread_create(&thread, NULL, wait_thread, &queue) == 0);
    while (!atomic_load(&waiter_started))
        sleep_ms(1);

    input_event_t event = {0};
    event.k.code = 7;
    assert(_input_queue_push(&queue, &event));
    assert(pthread_join(thread, NULL) == 0);
    assert(atomic_load(&waiter_done) == 1);
    assert(atomic_load(&callback_count) == 1);
    _input_queue_destroy(&queue);
}

static void test_wakeup_without_event_is_not_lost(void)
{
    queue_top_t queue;
    pthread_t thread;
    assert(_input_queue_init(&queue));
    atomic_store(&waiter_started, 0);
    atomic_store(&waiter_done, 0);
    atomic_store(&callback_count, 0);
    assert(pthread_create(&thread, NULL, wait_thread, &queue) == 0);
    while (!atomic_load(&waiter_started))
        sleep_ms(1);
    sleep_ms(10);
    _input_queue_wait_unlock(&queue);
    assert(pthread_join(thread, NULL) == 0);
    assert(atomic_load(&waiter_done) == 1);
    assert(atomic_load(&callback_count) == 0);
    _input_queue_destroy(&queue);
}

static void test_preposted_wakeup_and_timed_wait(void)
{
    queue_top_t queue;
    assert(_input_queue_init(&queue));
    atomic_store(&callback_count, 0);
    _input_queue_wait_unlock(&queue);
    _input_queue_wait(&queue, collect_count);
    assert(atomic_load(&callback_count) == 0);

    struct timespec start, deadline, finish;
    assert(clock_gettime(CLOCK_MONOTONIC, &start) == 0);
    deadline = start;
    deadline.tv_nsec += 50000000L;
    if (deadline.tv_nsec >= 1000000000L)
    {
        deadline.tv_nsec -= 1000000000L;
        ++deadline.tv_sec;
    }
    _input_queue_timedwait(&queue, collect_count, &deadline);
    assert(clock_gettime(CLOCK_MONOTONIC, &finish) == 0);
    const long elapsed_ms = (finish.tv_sec - start.tv_sec) * 1000L +
                            (finish.tv_nsec - start.tv_nsec) / 1000000L;
    assert(elapsed_ms >= 30 && elapsed_ms < 1000);
    _input_queue_destroy(&queue);
}

int main(void)
{
    test_fifo_and_growth();
    test_capacity_limit_rejects_overflow();
    test_concurrent_producers_preserve_each_fifo();
    test_push_wakes_waiter();
    test_wakeup_without_event_is_not_lost();
    test_preposted_wakeup_and_timed_wait();
    test_destroy_discards_pending_payloads();
    puts("android_input_queue_test: 7 tests passed");
    return 0;
}
