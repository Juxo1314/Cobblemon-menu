# Cobbleverse Menu (Fabric 1.21.1)

Menú dorado que se abre con **K** (configurable en Opciones > Controles) para el modpack Cobbleverse.

Opciones: **Misiones**, **Level Cap** (jefes de Radical Red de RCT), **Items** (categorías, buscador, recetas encadenadas),
**Pokémon** (Pokédex con stats, habilidades, shiny/Mega/Gigamax) y **Tipos** (tabla con barra cruzada).

## Compilar
Requiere Java 21.

    ./gradlew build

El jar queda en `build/libs/cobbleverse-menu-1.0.0.jar`. Ponlo en `mods/` junto a Fabric API (solo cliente).

## Misiones
La lista de misiones y los menús salen de `assets/cobbleverse_menu/menu/missions.json` (generado de Misiones.txt; los nodos con `"logo":1` son menús). Una misión se marca como hecha si existe un logro del datapack con el mismo título.

Copia `datapack/cobbleverse_menu_missions` a la carpeta `datapacks` del mundo (o del servidor) y haz `/reload`.
Las misiones salen como logros de Minecraft con aviso al completarse. Casi todas usan el criterio `minecraft:impossible`
(se completan con `/advancement grant @p only cobbleverse_menu:aventura/primer_paso`); cámbialos por los disparadores reales que quieras.
La pestaña Jefes usa el progreso de RCT.

## Configuración
- `assets/cobbleverse_menu/menu/categories.json`: categorías de Items (`leaf` usa patrones de id; `names` lista objetos por su nombre en el juego, en orden; lo que no coincide se anota en el log como «Items sin coincidencia») (se puede sobrescribir con un resource pack; añade ahí los namespaces de megapiedras).
- `assets/cobbleverse_menu/menu/bosses.json`: lista de jefes y niveles.
- Sprites opcionales de Pokémon: `textures/pokemon/<dex>[_shiny|_mega|_gmax].png` (96x96) en un resource pack con el namespace `cobbleverse_menu`. Sin ellos se muestra un marcador de color.

## Limitaciones conocidas
- No se pudo compilar ni probar en el entorno donde se escribió: pueden aparecer errores de API de Yarn al compilar.
- No muestra el modelo 3D real de Cobblemon (haría falta compilar contra su jar).
- Las categorías de items son heurísticas por nombre.

## PokéRadar

Muestra biomas (español + inglés) y condiciones de aparición. Los datos se leen del spawn pool de Cobblemon del mundo local (un jugador / LAN). En servidor dedicado, añade `assets/cobbleverse_menu/menu/spawns.json` con formato `{"<especie>": [entradas de spawn]}`.

## Botones superiores (menú principal)
- **Información**: edita `menu/info.json`.
- **Hogar**: `/sethome` (reemplaza el hogar anterior) y `/home`. Requiere el mod también en el servidor.
- **Calculadora**: daño estilo Showdown (`menu/moves.json`).
- **Mensajes**: usa `/msg` de vanilla; sonido al recibir.

## Aviso de misión
Prueba el aviso con `/avisomision` o `/avisomision <nombre de la misión>` (comando de cliente, no necesita permisos).

## Torneo Pokémon (botón de la copa, esquina superior izquierda)
Necesita el mod también en el servidor. Siempre hay inscripciones abiertas; el estado se guarda en `cobbleverse_tournament.json` (carpeta del mundo).
Requisito para inscribirse: derrotar al Entrenador Brendan (Lv 82, id `trainer_brendan_001a`). Cada inscrito recibe un puesto al azar; "Previa" muestra el cuadro (4 huecos que se amplían a 8, 16, 32... al llenarse); los huecos libres son pases directos al iniciar.
Comandos (admin, permiso nivel 2):
- `/torneo iniciar` cierra las inscripciones (mínimo 4, máximo 40) y empieza con el cuadro de la Previa.
- `/torneo ganador <jugador>` marca a mano el ganador de su combate pendiente.
- `/torneo inscribir <jugador>` / `/torneo quitar <jugador>` durante las inscripciones.
- `/torneo reiniciar` (o `cancelar`) borra todo y vuelve a abrir las inscripciones. `/torneo estado` lo puede usar cualquiera.
El ganador se registra solo cuando dos rivales de un combate pendiente pelean un combate Cobblemon 1v1 (por reflexión; si falla, usa `/torneo ganador`).
