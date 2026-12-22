# Burbuja

**Un reproductor de música para la pantalla externa del Galaxy Z Flip7.** Enciendes la pantalla con el teléfono
cerrado y ahí está tu canción, con los controles a mano.

Creada por [**@xXDatiXx**](https://github.com/xXDatiXx) · [**ArenasLabs**](https://xxdatixx.github.io/ArenasLabs/)

[**Descargar la última versión**](https://github.com/xXDatiXx/Burbuja/releases/latest)

| Clásico | Vinilo |
|---|---|
| <img src="docs/clasico.png" alt="Estilo Clásico: portada pequeña en un panel de vidrio sobre un cielo con burbujas"> | <img src="docs/vinilo.png" alt="Estilo Vinilo: un disco con la portada en el centro"> |
| **Portada** | **Cola** |
| <img src="docs/portada.png" alt="Estilo Portada: la imagen llena la pantalla y se funde con su color"> | <img src="docs/cola.png" alt="Cola de canciones abierta sobre un panel de vidrio"> |

## Qué hace

Burbuja no reproduce música: controla la app que ya está sonando, como Spotify.

- Aparece sola sobre la pantalla de bloqueo y se quita al abrir el teléfono o tras un rato en pausa.
- Toma los colores de la portada y sigue el modo oscuro del teléfono.
- Tiene tres estilos: **Clásico**, **Portada** (la imagen llena la pantalla) y **Vinilo** (un disco que gira).
- Muestra la cola y deja elegir dónde suena la música.
- En pódcasts y audios largos ofrece saltos de 15 y 30 segundos, y velocidad si la app la permite.
- Si hay dos apps de música abiertas, cambia de una a otra.

## Privacidad

- **Sin internet:** la app no pide ese permiso.
- **Sin analíticas ni anuncios.**
- **Tus notificaciones no se leen ni se guardan.**
- **El desbloqueo lo hace siempre Android.** Con el teléfono bloqueado, la cola, la salida de audio y abrir la app de
  música piden desbloquear primero.

| Permiso | Para qué |
|---|---|
| Acceso a notificaciones | Android lo exige para ver y controlar la música de otras apps |
| Aparecer encima | Abrir el reproductor al encender la pantalla externa |

## Instalar

Probada en un **Galaxy Z Flip7** con One UI 9. En otros Flip con Android 13 o superior puede abrirse, pero los botones
podrían no quedar bien respecto a las cámaras. No funciona en teléfonos sin pantalla externa.

1. En el teléfono, descarga el archivo `.apk` de la [última versión](https://github.com/xXDatiXx/Burbuja/releases/latest).
2. Si usas **Auto Blocker** (Ajustes → Seguridad y privacidad), desactívalo mientras instalas.
3. Abre el archivo y permite **instalar apps desconocidas** cuando Android lo pida.
4. Abre Burbuja y activa los dos permisos.
5. Vuelve a activar Auto Blocker, pon música, cierra el teléfono y enciende la pantalla externa.

Para actualizar, instala el APK nuevo encima: se conservan los permisos y los ajustes.

<details>
<summary><b>Si algo no funciona</b></summary>

- **Sale "Ajuste restringido" al dar un permiso:** Ajustes → Aplicaciones → Burbuja → menú ⋮ → **Permitir ajustes
  restringidos**, e inténtalo de nuevo.
- **El reproductor no aparece:** comprueba que la música esté sonando (en pausa se oculta a los 5 minutos) y que tu app
  de música esté activada en los ajustes de Burbuja.
- **Hay franjas negras:** toca el botón de Samsung que sale abajo, con dos flechas, hasta volver a pantalla completa.
- **El botón de la bocina no abre nada:** usa una función de Samsung sin documentar que puede cambiar con One UI.

</details>

<details>
<summary><b>Comprobar que el APK es el original</b></summary>

`apksigner verify --print-certs <archivo>.apk` debe mostrar esta firma SHA-256:

    60e748603a0ddf9beb2f1a16ff6f4ebd8adf16f2ce822c22370f7a18a3903d3c

</details>

## Gestos

| Gesto | Acción |
|---|---|
| Deslizar la canción a los lados | Cambiar de canción |
| Tocar la portada | Abrir la app de música |
| Tocar dos veces la portada | Pausar o reproducir |
| Mantener pulsada la canción y mover el dedo | Volumen (en estilo Portada, sobre el título) |
| Arrastrar la barra | Moverse por la canción |
| Tocar el título o el botón de lista | Ver la cola |
| Deslizar hacia arriba | Desbloquear |

## Compilar

Hecha con Kotlin, Jetpack Compose y shaders AGSL. Requiere JDK 21 y el SDK de Android 37.1.

    ./gradlew assembleRelease
    ./gradlew testDebugUnitTest

El APK queda en `app/build/outputs/apk/release/`. La clave de firma no está en el repositorio: se lee de
`~/.config/burbuja/firma.properties` (`archivo`, `alias` y `clave`). Sin ella se usa la firma de pruebas, y ese APK no se
puede instalar encima del publicado.

La versión de pruebas incluye una vista con datos falsos:

    adb shell am start --display 1 -n app.burbuja/.PreviewActivity --ei estilo 1 --ez night true --ez podcast true --ez varias true

## Licencia

Copyright © 2026 [xXDatiXx](https://github.com/xXDatiXx) · [ArenasLabs](https://xxdatixx.github.io/ArenasLabs/)

Burbuja es software libre bajo la [GNU GPL, versión 3](LICENSE): puedes usarla, modificarla y compartirla, pero si
distribuyes una versión modificada debes ofrecer su código bajo la misma licencia. Se ofrece sin ninguna garantía.

El código de la versión 1.2 y anteriores se publicó con licencia MIT.

La tipografía [Hanken Grotesk](licenses/HankenGrotesk-OFL.txt) usa la SIL Open Font License.

<sub>Proyecto independiente, sin relación con Samsung ni Spotify. Sus nombres pertenecen a sus dueños.</sub>
