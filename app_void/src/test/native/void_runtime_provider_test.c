#include "void_runtime_provider.h"
#include <assert.h>
#include <stdio.h>
#include <string.h>

typedef struct { int init, stop, egl, vk, release, fail; int token; } fake_t;
static int init(void *u, char *e, size_t n) {
    fake_t *f=u; ++f->init;
    if (f->fail) { if (e && n) snprintf(e,n,"init failure"); return 0; }
    return 1;
}
static void stop(void *u) { ++((fake_t *)u)->stop; }
static int egl(void *u,const char *p,void_runtime_egl_requirement_t r,void **h,char *e,size_t n) {
    fake_t *f=u; (void)e;(void)n; assert(p && *p);
    assert(r==VOID_RUNTIME_EGL_APP_NAMESPACE || r==VOID_RUNTIME_EGL_ISOLATED_NAMESPACE);
    ++f->egl; *h=&f->token; return 1;
}
static int vk(void *u,void_runtime_vulkan_mode_t m,const char *d,const char *s,const char *q,void **h,char *e,size_t n) {
    fake_t *f=u; (void)s;(void)q;(void)e;(void)n;
    if(m==VOID_RUNTIME_VULKAN_CUSTOM_DRIVER_ISOLATED) assert(d && *d);
    ++f->vk; *h=&f->token; return 1;
}
static void release(void *u,void_runtime_resource_t r,void *h) {
    fake_t *f=u; assert(h==&f->token); assert(r>=VOID_RUNTIME_RESOURCE_EGL && r<=VOID_RUNTIME_RESOURCE_VULKAN_CUSTOM_DRIVER); ++f->release;
}
static void setup(void_runtime_provider_backend_t *b,fake_t *f,uint64_t caps) {
    memset(b,0,sizeof(*b)); b->abi_version=VOID_RUNTIME_PROVIDER_ABI_VERSION;
    b->struct_size=sizeof(*b); b->capabilities=caps; b->userdata=f;
    b->initialize=init; b->shutdown=stop; b->prepare_egl=egl;
    b->prepare_vulkan=vk; b->release_handle=release;
}

int main(void) {
    fake_t f={0}; void_runtime_provider_backend_t b; void_runtime_provider_t *p=NULL;
    void_runtime_handle_t *h=NULL; char error[VOID_RUNTIME_PROVIDER_ERROR_CAPACITY]={0};
    setup(&b,&f,VOID_RUNTIME_CAP_EGL_APP_NAMESPACE|VOID_RUNTIME_CAP_VULKAN_SYSTEM_LOADER);
    assert(void_runtime_provider_create(&b,&p)==VOID_RUNTIME_OK);
    assert(void_runtime_provider_prepare_egl(p,"libEGL.so",VOID_RUNTIME_EGL_APP_NAMESPACE,&h,error,sizeof(error))==VOID_RUNTIME_ERROR_INVALID_STATE);
    assert(void_runtime_provider_initialize(p)==VOID_RUNTIME_OK);
    assert(void_runtime_provider_prepare_egl(p,"libEGL.so",VOID_RUNTIME_EGL_ISOLATED_NAMESPACE,&h,error,sizeof(error))==VOID_RUNTIME_ERROR_ISOLATION_REQUIRED);
    assert(!h && f.egl==0);
    assert(void_runtime_provider_prepare_egl(p,"libEGL.so",VOID_RUNTIME_EGL_APP_NAMESPACE,&h,error,sizeof(error))==VOID_RUNTIME_OK);
    assert(h && void_runtime_handle_get_native(h)==&f.token);
    assert(void_runtime_provider_shutdown(p)==VOID_RUNTIME_ERROR_HANDLES_STILL_ACTIVE);
    assert(void_runtime_handle_release(h)==VOID_RUNTIME_OK && f.release==1);
    assert(void_runtime_provider_prepare_vulkan(p,VOID_RUNTIME_VULKAN_CUSTOM_DRIVER_ISOLATED,"libdrv.so",NULL,NULL,&h,error,sizeof(error))==VOID_RUNTIME_ERROR_ISOLATION_REQUIRED);
    assert(!h && f.vk==0);
    assert(void_runtime_provider_prepare_vulkan(p,VOID_RUNTIME_VULKAN_SYSTEM,NULL,NULL,NULL,&h,error,sizeof(error))==VOID_RUNTIME_OK);
    assert(void_runtime_handle_release(h)==VOID_RUNTIME_OK);
    /* QGL redirection is never accepted on the ordinary system-loader path. */
    assert(void_runtime_provider_prepare_vulkan(p,VOID_RUNTIME_VULKAN_SYSTEM,NULL,NULL,"qgl.xml",&h,error,sizeof(error))==VOID_RUNTIME_ERROR_INVALID_ARGUMENT);
    assert(!h && f.vk==1);
    assert(void_runtime_provider_shutdown(p)==VOID_RUNTIME_OK);
    assert(void_runtime_provider_destroy(p)==VOID_RUNTIME_OK && f.stop==1);

    memset(&f,0,sizeof(f)); setup(&b,&f,VOID_RUNTIME_CAP_VULKAN_CUSTOM_DRIVER_ISOLATED);
    assert(void_runtime_provider_create(&b,&p)==VOID_RUNTIME_OK);
    assert(void_runtime_provider_initialize(p)==VOID_RUNTIME_OK);
    assert(void_runtime_provider_prepare_vulkan(p,VOID_RUNTIME_VULKAN_CUSTOM_DRIVER_ISOLATED,"libdrv.so",NULL,"qgl.xml",&h,error,sizeof(error))==VOID_RUNTIME_ERROR_CAPABILITY_UNAVAILABLE);
    assert(!h && f.vk==0);
    assert(void_runtime_provider_shutdown(p)==VOID_RUNTIME_OK);
    assert(void_runtime_provider_destroy(p)==VOID_RUNTIME_OK);

    memset(&f,0,sizeof(f)); f.fail=1; setup(&b,&f,0);
    assert(void_runtime_provider_create(&b,&p)==VOID_RUNTIME_OK);
    assert(void_runtime_provider_initialize(p)==VOID_RUNTIME_ERROR_INITIALIZATION_FAILED);
    assert(void_runtime_provider_get_state(p)==VOID_RUNTIME_PROVIDER_FAILED && f.stop==1);
    assert(void_runtime_provider_shutdown(p)==VOID_RUNTIME_OK);
    assert(void_runtime_provider_destroy(p)==VOID_RUNTIME_OK);

    setup(&b,&f,VOID_RUNTIME_CAP_VULKAN_QGL_INTERCEPT);
    assert(void_runtime_provider_create(&b,&p)==VOID_RUNTIME_ERROR_INVALID_ARGUMENT);
    puts("void_runtime_provider_test: all tests passed");
    return 0;
}
