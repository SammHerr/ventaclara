# Cómo abrir y ejecutar VentaClara en Android Studio (Windows)

Guía paso a paso para la carpeta `C:\Users\herre\OneDrive\Documentos\Inventario`. El proyecto ya está listo: no hay que editar ningún archivo.

## 1. Instalar o actualizar Android Studio

1. Descarga la versión estable más reciente desde <https://developer.android.com/studio> e instálala con las opciones por defecto (incluye su propio Java, no necesitas instalar otro).
2. Si ya lo tienes, ve a **Help › Check for Updates** y actualiza. El proyecto usa Android Gradle Plugin 9.5, que requiere una versión reciente.

## 2. (Recomendado) Sacar el proyecto de OneDrive

OneDrive sincroniza cada archivo que Gradle genera (miles) y puede bloquearlos a mitad de la compilación, lo que causa errores raros del tipo *"Unable to delete directory"*.

- Opción sencilla: copia la carpeta `Inventario` a `C:\Proyectos\Inventario` y abre esa copia.
- Si prefieres dejarla en OneDrive: clic derecho en la carpeta › **Mantener siempre en este dispositivo**, y si aparece algún error de archivos bloqueados, pausa la sincronización mientras compilas.

## 3. Abrir el proyecto

1. Abre Android Studio › **Open** (o *File › Open*).
2. Elige la carpeta `Inventario` (la que contiene `settings.gradle.kts`) y pulsa **OK**.
3. Si pregunta **Trust project?**, elige **Trust Project**.
4. Espera a que termine la **sincronización de Gradle** (barra inferior). La primera vez descarga Gradle 9.9 y todas las librerías: puede tardar de 5 a 15 minutos según tu internet.

## 4. Instalar el SDK que pide el proyecto (si lo pide)

El proyecto compila contra **Android SDK Platform 37.2**.

- Si al sincronizar aparece *"Failed to find target android-37.2"* o un enlace **Install missing SDK package(s)**, haz clic en él y acepta las licencias.
- Alternativa manual: **Tools › SDK Manager › SDK Platforms**, marca *Show Package Details*, activa **Android 37.2** y pulsa **Apply**. En la pestaña **SDK Tools** confirma que tienes *Android SDK Build-Tools 37* y *Android SDK Platform-Tools*.
- Luego **File › Sync Project with Gradle Files** (ícono del elefante).

> El archivo `local.properties` (ruta del SDK) lo crea Android Studio solo; no lo copies de otra computadora.

## 5. Elegir dónde correr la app

**Opción A: tu teléfono (recomendada, más rápida)**

1. En el teléfono: *Ajustes › Acerca del teléfono* y toca 7 veces **Número de compilación** para activar el modo desarrollador.
2. *Ajustes › Sistema › Opciones de desarrollador* › activa **Depuración por USB**.
3. Conecta el cable USB y acepta el mensaje *"¿Permitir depuración USB?"* en el teléfono.
4. El teléfono aparece en la lista de dispositivos, arriba en Android Studio.

**Opción B: emulador**

1. **Tools › Device Manager › + › Create Virtual Device**.
2. Elige *Pixel 8* (o similar) › imagen del sistema con API 35 o superior › **Finish**.
3. Selecciónalo en la lista de dispositivos.

## 6. Ejecutar

1. Arriba, la configuración debe decir **app**.
2. Pulsa **Run ▶** (o `Mayús + F10`).
3. La app se instala y abre. Para probarla: **Inventario › Agregar producto**, o en **Más › Ajustes** elige tu nivel NICE para que el costo se calcule solo.

## 7. Comandos útiles (opcional)

Desde la terminal de Android Studio (pestaña **Terminal**, abajo):

```bat
gradlew.bat assembleDebug      :: crea el APK en app\build\outputs\apk\debug\
gradlew.bat installDebug       :: lo instala en el teléfono conectado
gradlew.bat test               :: corre todas las pruebas automáticas
```

El APK de `app\build\outputs\apk\debug\app-debug.apk` también se puede mandar por WhatsApp o cable a otro teléfono e instalar (hay que permitir "instalar apps desconocidas").

## 8. Problemas comunes

| Mensaje | Solución |
|---|---|
| *Failed to find target android-37.2* | Paso 4 |
| *Unsupported Java* / *JDK 17 required* | *File › Settings › Build Tools › Gradle › Gradle JDK* › elige **jbr-21** (el Java que trae Android Studio) |
| *Unable to delete directory…* | Archivos bloqueados por OneDrive o antivirus: paso 2, luego *Build › Clean Project* |
| *The project is using an incompatible version of the Android Gradle plugin* | Actualiza Android Studio (paso 1) |
| El teléfono no aparece | Revisa el cable (que sea de datos), acepta el permiso USB, cambia el modo USB a "Transferencia de archivos" |
| La sincronización falla por red | Revisa internet o proxy; luego *File › Sync Project with Gradle Files* |
