# Burbuja

Reproductor para la pantalla externa del Galaxy Z Flip7. Cuando hay música sonando y se enciende la
pantalla externa, aparece sobre el bloqueo y controla la app que esté sonando.

- Sin permiso de internet, sin analíticas y sin leer ni guardar notificaciones.
- El desbloqueo lo hace siempre Android.

## Instalar

Hecha y probada en un **Galaxy Z Flip7** con One UI 9. En otros Flip con Android 13 o superior puede abrirse, pero
los botones podrían no quedar bien respecto a las cámaras. No funciona en teléfonos sin pantalla externa.

1. Descarga `Burbuja-1.2.apk` desde la sección [Releases](../../releases/latest) en el teléfono.
2. Si está activo **Auto Blocker** (Ajustes → Seguridad y privacidad), desactívalo mientras instalas.
3. Abre el archivo y permite **instalar apps desconocidas** cuando Android lo pida.
4. Abre Burbuja y activa los dos permisos que aparecen.
5. Si sale **"Ajuste restringido"**: Ajustes → Aplicaciones → Burbuja → menú ⋮ → **Permitir ajustes restringidos**, y
   repite el paso 4.
6. Vuelve a activar Auto Blocker si lo usabas, pon música, cierra el teléfono y enciende la pantalla externa.

Para actualizar, instala el APK nuevo encima: se conservan los permisos y los ajustes.

**¿No aparece?** Comprueba que la música esté sonando (en pausa se oculta a los 5 minutos) y que la app de música esté
activada en los ajustes de Burbuja.

**Comprobar la descarga** (opcional): `apksigner verify --print-certs Burbuja-1.2.apk` debe mostrar la firma SHA-256
`60e748603a0ddf9beb2f1a16ff6f4ebd8adf16f2ce822c22370f7a18a3903d3c`.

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

La clave de firma no está en el repositorio: se lee de `~/.config/burbuja/firma.properties` (`archivo`, `alias` y
`clave`). Sin ella se usa la firma de pruebas, y ese APK no puede instalarse encima del publicado.

Pruebas de la lógica: `./gradlew testDebugUnitTest`.

La versión de pruebas incluye una vista con datos falsos:

    adb shell am start --display 1 -n app.burbuja/.PreviewActivity --ez night true --ez podcast true --ez varias true --ei estilo 1

## Licencia

Código bajo licencia [MIT](LICENSE). Tipografía Hanken Grotesk bajo
[SIL Open Font License](licenses/HankenGrotesk-OFL.txt).
