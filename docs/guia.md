# Fairy Expand 0.17

**Sin móvil** agrupa ocho escenas del controlador. Pulsa ▶ y espera la lectura antes de salir. La lectura identifica la escena, sin medir la luz emitida. No se requiere una conexión permanente para enviar estas escenas.

**Movimiento por tira** ofrece seis patrones DIY con movimiento local según el [protocolo de las guirnaldas](https://github.com/nzrutman/hello_fairy_ble/blob/main/PROTOCOL_STRING.md#single-row-diy-patterns). Se reemplaza el último dibujo. La compatibilidad depende del controlador. Cada ciclo recorre 200 LED y puede perder fase respecto a las otras tiras. Pendiente de verificación visual.

**En vivo** incluye diez ondas con fondo iluminado. La espiral inicial baja desde la punta y vuelve. Estas animaciones de 600 LED necesitan la app abierta porque las calcula el teléfono.

**Audio** ofrece diez villancicos en dos timbres, con un tempo más alegre en Serie clásica. También puedes repetir el audio de un archivo local desde el selector de Android.

En Escenas → En vivo, abre Espirales. La primera baja desde la punta y después regresa. Auroras y Seda viva mantienen el fondo encendido. Para cambiar el ritmo o la distribución de colores, entra en Editar.

**Espacio** recorre las caras del pino según el mapa de LED. Sin mediciones usa la hélice estimada. Para identificar un lado, pulsa Ruleta y Mostrar el frente. El participante 1 se coloca ahí y los demás se reparten por igual hacia la derecha mirando al árbol. Detener libera el control del juego y permite cambiar la cantidad de personas o el sonido. El resultado selecciona un sector al azar, sin detectar personas. Los pitidos se programan cuando el teléfono termina de enviar cada cambio de sector. Las tiras pueden presentar retraso.

## Calibrar

1. Antes de medir, ajusta el orden, los tramos verticales, las inversiones y el sentido del montaje en Luces y Dibujo. Si cambias de montaje, revisa el mapa antes de reutilizarlo.
2. En Mapa, abre la cámara y apoya el teléfono en vertical. Alinea la punta y la base con el triángulo. Evita espejos y otras luces. Se alternan patrones luminosos. Evita el escaneo si alguien es sensible a los destellos.
3. Selecciona Frente y lee sin mover el teléfono durante los 24 patrones. Para cubrir otras caras muévete un cuarto de vuelta alrededor del árbol y selecciona el lado correspondiente. La derecha se define mirando desde el frente. La cámara solo se necesita para esta lectura.
4. Comprueba el frente y corrige LED individuales si es necesario. Solo se guardan estimaciones de ángulo y altura en el teléfono. La perspectiva y los reflejos pueden producir errores. Las luces ocultas conservan su posición teórica. El mapa se utiliza para el pino 3D y los efectos espaciales. Los efectos lineales siguen el orden del cable.

## Audio

Audio reproduce villancicos en el teléfono, incluso al salir de la app. Elige Serie clásica o Caja musical y una canción, o inicia el orden aleatorio. Detén el sonido desde Audio o la notificación. Los efectos Bluetooth por LED requieren mantener la aplicación abierta. Música, en cambio, activa los micrófonos de las tiras y sustituye la escena. El teléfono no necesita permiso de micrófono.

## Usar el mismo árbol desde otro teléfono

1. En el teléfono de origen, detén el efecto y abre **Luces → Compartir montaje → Exportar**. Elige Descargas y guarda Mi-arbol.json.
2. Comparte el archivo en privado. Contiene las tres direcciones Bluetooth en texto legible, los nombres, el orden, las inversiones, tramos, mapa, grupos, ajustes de color, brillo, favoritos, dibujo actual si existe y copias de efectos. No incluye imágenes de la cámara. No lo subas a un repositorio ni lo adjuntes a reportes de errores.
3. Cierra la app de origen. En el otro teléfono instala la edición pública de la versión 0.16 o posterior y permite el acceso a dispositivos cercanos. En **Luces → Importar** selecciona el archivo, revisa el resumen y pulsa **Aplicar**. Si ya había otro montaje, expórtalo antes. La aplicación se reinicia.
4. Pulsa Buscar si hace falta y comprueba el frente. Solo un teléfono a la vez debe controlar las tiras. Una copia es una foto de los ajustes en el momento de exportar. Vuelve a compartirla si cambias el montaje o la calibración.
