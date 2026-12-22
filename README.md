# Burbuja

Reproductor para la pantalla externa del Galaxy Z Flip7. Cuando hay música sonando y se enciende la
pantalla externa, aparece sobre el bloqueo y controla la app que esté sonando.

- Sin permiso de internet, sin analíticas y sin leer ni guardar notificaciones.
- El desbloqueo lo hace siempre Android.

## Permisos

- **Acceso a notificaciones:** Android lo exige para ver y controlar la reproducción de otras apps.
- **Aparecer encima:** permite abrir el reproductor desde segundo plano.

## Estilos

Se eligen en los ajustes: **Clásico** (cielo y portada pequeña), **Portada** (la imagen llena la pantalla) y
**Vinilo** (un disco que gira con la música).

## Gestos

- Deslizar la canción a los lados: cambiarla.
- Tocar la portada: abrir la app de música. Doble toque: pausar o reproducir.
- Botón de bocina: elegir dónde suena (panel de Samsung, sin documentar: puede cambiar con One UI).
- Botón de flechas, si hay varias apps de música abiertas: pasar a la siguiente.
- En pódcasts y audios largos: saltos de 15 y 30 segundos, y velocidad si la app la permite.
- Mantener pulsada la canción y mover el dedo: volumen.
- Botón de lista (arriba a la derecha) o tocar el título: ver la cola.
- Deslizar hacia arriba: desbloquear.

## Compilar

Requiere JDK 21 y el SDK de Android 37.1.

    ./gradlew assembleRelease
    adb install -r app/build/outputs/apk/release/app-release.apk

La versión final usa la firma de pruebas de este equipo (`~/.android/debug.keystore`). Si se pierde,
habrá que desinstalar la app y volver a dar los permisos.

Pruebas de la lógica: `./gradlew testDebugUnitTest`.

La versión de pruebas incluye una vista con datos falsos:

    adb shell am start --display 1 -n app.burbuja/.PreviewActivity --ez night true --ez podcast true --ez varias true --ei estilo 1
