# Compilar o VOID Launcher

## Requisitos
- JDK 17
- Android SDK 36
- Android NDK 29.0.14206865
- Git com suporte a submódulos
- Gradle Wrapper incluído

## Preparação
```bash
git clone --recurse-submodules https://github.com/blessedb0/VoidLauncher.git
cd VoidLauncher
git checkout void-launcher
git submodule update --init --recursive
```

## APK completo
```bash
./gradlew :app_void:assembleFullDebug
```
Saída: `app_void/build/outputs/apk/full/debug/app_void-full-debug.apk`

## APK sem runtime
```bash
./gradlew :app_void:assembleNoruntimeDebug
```
Saída: `app_void/build/outputs/apk/noruntime/debug/app_void-noruntime-debug.apk`

## CI e downloads
A automação está em `.github/workflows/android.yml`. APKs de builds concluídas são publicados em [Releases](https://github.com/blessedb0/VoidLauncher/releases) e Actions Artifacts.
