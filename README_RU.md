# VOID Launcher

**Minecraft: Java Edition на Android.**

VOID Launcher — Android-приложение с собственным монохромным интерфейсом, управлением игровыми экземплярами и встроенным каталогом контента.

- [Основная документация на португальском](README.md)
- [Документация на английском](README_EN.md)
- [Скачать сборки](https://github.com/blessedb0/VoidLauncher/releases)
- [Тестовые сборки GitHub Actions](https://github.com/blessedb0/VoidLauncher/actions/workflows/android.yml)

## Сборка

Требования: Git с поддержкой submodules, JDK 17, Android SDK и NDK 29.0.14206865.

```bash
git clone --recurse-submodules https://github.com/blessedb0/VoidLauncher.git
cd VoidLauncher
git checkout void-launcher
./gradlew :app_void:assembleFullDebug
```

APK будет создан в:

```
app_void/build/outputs/apk/full/debug/app_void-full-debug.apk
```

## Текущий статус

Проект находится в разработке. Совместимость зависит от устройства, графического драйвера и версии Minecraft. Перед сообщением об ошибке укажите модель устройства, версию Android, сборку VOID, версию Minecraft и загрузчик модов.

## Компоненты и лицензии

Часть текущей реализации основана на адаптированных компонентах более ранних открытых проектов и внешних библиотеках. Обязательные уведомления об авторских правах и лицензиях сохраняются в соответствующих каталогах.

- [MojoLauncher](https://github.com/MojoLauncher/MojoLauncher)
- [PojavLauncher](https://github.com/PojavLauncherTeam/PojavLauncher)
- [Лицензия LGPL-3.0](LICENSE)

VOID Launcher не связан с Mojang Studios или Microsoft.
