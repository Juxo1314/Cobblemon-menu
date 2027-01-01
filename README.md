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

## Capturas por tipo
Diagnóstico en el juego: `/capturas` muestra si el enlace con Cobblemon está activo y tus conteos. Admin: `/capturas dar <jugador> <tipo en inglés> <n>`.

El servidor cuenta las capturas de cada jugador por tipo (`cobbleverse_captures.json` en el mundo) para las misiones "Captura N Pokemons de Tipo X". La primera vez que un jugador entra, parte de los Pokémon que ya tiene en el equipo y el PC; después suma cada captura con Pokébola. Si en el log aparece "Capturas: no se pudo enlazar con Cobblemon", el conteo no funciona.

## Incursiones y Torre Batalla
- Incursiones (Cobblemon Raid Dens): se cuenta cada victoria por tier (evento `RAID_END`), desde que instalas esta versión.
- Torre Batalla (Cobblemon Battle Tower): cada 2 s se lee el piso actual del jugador y se guarda el máximo por modo, equipo y legendarios.
- `/capturas` muestra también el estado del enlace con ambos mods y los valores de la torre.

## Progreso guardado
El progreso de las misiones "Consigue/Elabora" se guarda en `config/cobbleverse_menu_progress.json` (máximo alcanzado por jugador): soltar los objetos ya no reinicia la misión. Borra ese archivo para empezar de cero.

## Conjuntos de objetos, zonas arqueológicas y diagnóstico
- Las misiones "Consigue las N X" (MegaPiedras, MegaPulseras, Cristales Z, Pulseras Z) leen sus ids de `menu/idsets.json`. Un objeto que hayas tenido alguna vez queda contado.
- "Visita todas la Zonas Arqueologicas": 23 estructuras de fósiles de Cobblemon, se marcan al pasar por ellas.
- `/buscaritem` (sin texto) lista los ids de las misiones que no existen en el juego; `/buscaritem <texto>` busca objetos por id.

## Ids sueltas y aviso de zonas
- `menu/itemids.json`: título de la misión (minúsculas, sin tildes) -> id del objeto, para las misiones "Consigue" que no se reconocen por nombre.
- Signo "!" a la derecha de la hotbar: verde (cerca de una zona arqueológica sin visitar, hasta 96 bloques), amarillo (menos de 48), rojo (menos de 20). Se visita a menos de 10 bloques.
- `/progresoelabora`: muestra qué objetos "snack" reconoce el mod y cuánto lleva contado.

Se quitó la misión de Zona Arqueológica (y su signo "!"). Bonguris, Mentas y PokeCañas se leen de `menu/itemids.json` (varias ids posibles separadas por `|`).

Se quitó la misión PokeSnaks. "Piedras Electrico" pasó a "Piedras Trueno". Los iconos de Maestro Pokémon usan `textures/gui/type_*.png` (recortados de types.png). Los ids de Obj. Legendarios están en `menu/itemids.json`.

Logos de Incursiones (`logo_tier1..7.png`) y Torre Batalla (`logo_t_<formato>[_<modo>[_con|sin]].png`) en `textures/gui`; se eligen por la ruta del menú y se dibujan con su proporción original.

## Iconos por misión y skins
- `textures/gui/sprites.png` + `menu/sprites.json`: atlas con los iconos de Capturas, Pokeballs, Incursiones y Torre Batalla (clave = tipo/objeto/tier/formato + número). Se dibujan en cada fila de misión.
- `textures/boss/*.png`: skins de los bosses recortadas (frente 16x32) desde la carpeta `single`.
- Torre Batalla: se agregó "Supera el Piso 170" en las 14 combinaciones.

## Bolsas de recompensas y recompensas de misiones
- Objetos: `cobbleverse_menu:reward_bag_1` .. `reward_bag_5` (pestaña Herramientas del creativo). Clic derecho = objetos al azar.
- `config/cobbleverse_menu/bag_loot.json`: por tier, `min_items`/`max_items` y un `pool` de objetos (`id`, `min`, `max`, `weight`). Se eligen objetos distintos según el peso.
- `config/cobbleverse_menu/mission_rewards.json`: una entrada por misión (`"ruta|título"`), con `bolsa` (0-5) e `items` extra. Las claves que empiezan con `_` son separadores. Por defecto todas están vacías (sin recompensa).
- Los archivos se crean la primera vez desde `src/main/resources/defaults/`. Si ya existen en `config`, edita esos (o bórralos para regenerarlos). `/recompensas recargar` los vuelve a leer sin reiniciar.
- En el menú de misiones, una misión completada con recompensa pendiente brilla en dorado con "¡Recoger!"; un clic la entrega.
- Comandos (nivel 2): `/recompensas recargar`, `/recompensas reiniciar <jugador>`, `/bolsa dar <jugador> <tier> [cantidad]`, `/listaritems` (guarda todos los ids del modpack en `config/cobbleverse_menu/items_ids.txt`).
