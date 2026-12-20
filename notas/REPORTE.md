# REPORTE WATERFrAMES

Corte: 2026-12-19, rama `1.21.1` (master). Junta lo útil de las notas viejas (`FEATURES`, `ISSUES`, `ISSUE-73-PLAN`,
`REPORT`, `MEDIA-REDISENO`, `SANITIZACION`, `OVERLAYS-INGAME`, `README_old`), revisado contra el código y GitHub.

## 1. Estado

- **Publicado:** 3.0.0-alpha.2 (2026-12-03) para 1.21.1 NeoForge/Fabric y 1.20.1 Forge.
- **Siguiente:** 3.0.0.3 ALPHA en `CHANGELOG.md`: slot de item, `/playvideo` y `/playoverlay`, WaterVision incompatible.
- **Ramas:** `1.21.1` master, `1.20.1` port de master. Siguen en 2.1.x con WaterMedia v2 (VLC): `26.2`,
  `1.20.1-fabric`, `1.21.1-fabric`.
- **Versiones soportadas:** 1.20.1, 1.21.1, 1.21.11, 26.1.3, 26.2.x. Abandonadas: 1.21.5, 1.21.8.
- **Bugs de las notas viejas:** todos cerrados con 3.0.0-alpha.2 por la reescritura: #239, #270, #279, #282, #283,
  #289, #290, #292, #295, #297, #298. Sin acción: #281 (1.21.8), #284 (anti-bot de YouTube), #294 (duplicado de #290).

## 2. Issues abiertos

| # | Pide | Estado en el código | Acción sugerida |
|---|---|---|---|
| #315 | Sin sonido desde 3.x | Con la integración de sonido los displays siguen los sliders MASTER y "Discos" (`RECORDS`). El log solo muestra un video de YouTube borrado por copyright | Hipótesis a confirmar con el reporter: slider "Discos" en 0 |
| #307 | Crash al añadir link con la playlist vacía | Reportado el 2026-10-15 sobre 2.1.x. `DisplayScreen.append` actual no muestra el fallo a la lectura (no probado en juego) | Pedir log o reproducir en 3.0 y cerrar |
| #254 | El config cliente no apaga nada | `overrideConfig.keepRendering=false` solo corta `DisplayRenderer`: el reproductor abre, decodifica, suena y llama al sitio | Ver §4.2 |
| #73 | Roadmap v3 | Ver §3 | |
| #296 | Migrar desde LittleFrames | No iniciado | Conversor de NBT. Si ambos mods no cargan juntos, tiene que ser offline (leer las regiones) |
| #276 | Port a 1.21.11 | Planeado | |
| #271 | Unir frames en una pared | Un frame ya escala hasta 256x256 (`maxWidth`/`maxHeight`, default 40) | Unir frames separados = render por UV de cada tile, sin bloqueo de WaterMedia |
| #257 | Hospedar imágenes en el servidor | `UploadScreen` sube al servidor de archivos de WaterMedia (`water://remote/<id>`) | Confirmar en servidor dedicado y cerrar |
| #245 | Más distancia, un remoto para varios displays, enlazar displays | Distancias hasta 512 por config (default 64). Remoto múltiple y enlace: no iniciados | Subir defaults o mostrar el límite en la UI. Lo demás va con el Smart Remote (§3) |
| #243 | Reproductores VHS/DVD | El slot y el tag `waterframes:display_items` son la base, el item aún no cambia lo que se reproduce | Item con URL que reemplace la reproducción mientras está dentro |
| #183 | Explorador de archivos | `UploadScreen` ya abre el selector del sistema (`TinyFileDialogs`), pero sube el archivo al servidor de archivos | Cerrar si eso cubre el uso local |
| #158 | Volumen personal | Displays siguen el slider "Discos", `/playvideo` y overlay siguen MASTER | Responder y cerrar, o pedir categoría propia |
| #149 | Offset libre de la imagen | Solo anclas 3x3 | Claves nuevas en `DisplayData` + control en la pestaña Render |
| #107 | TV CRT 4:3 | `TV_BOX` es una TV estilo Minecraft, no CRT. Los assets de `golden_projector` existen sin bloque | Bloque nuevo sobre `DisplayCaps` |

## 3. Roadmap #73

**Hecho:** playlists siempre activas, subida de archivos, pantalla por pestañas (Sources, Render, Media, Redstone),
audio 3D estéreo, pistas de audio y calidad de video, slot de item, comandos de video. Sound Physics Remastered
probablemente ya funciona en NeoForge porque `DisplaySound` pasa por la ruta de streaming (`PlayStreamingSourceEvent`).
Es inferencia del plan viejo, no probado en juego.

**Pendiente** (notas de viabilidad):
- **USB:** item con data component de playlist, mismo patrón que `RemoteData`/`CodecManager`. Base de Radios,
  Tablet, Smart Remote y VHS (#243).
- **Baterías FE** (desechable, recargable, creativa): sin wireless (rechazado), opcional por config. Fabric no trae
  FE, necesitaría otra API de energía (inferencia, no verificado).
- **Remote rework:** ya va por display y valida dimensión. Faltan batería y modo "focus".
- **Smart Remote:** universal, en atril (`ItemTags.LECTERN_BOOKS` o evento de uso), guarda playlists.
- **Tablet:** el riesgo más alto. Sesión y reloj se identifican por `BlockPos`, un item necesita otra identidad.
- **Radios:** solo audio. El renderer ya salta el quad sin textura y el reloj del servidor funciona igual.
- **Bloques:** TV inclinada (los modelos JSON solo giran ±22.5/45°, 15° solo en render libre), Projector Squared
  (un quad por cara horizontal), CCTV/CRT 1:1, proyección cortada en el primer bloque sólido (`Level.clip`, cachear).
- **PEM, HACK, Hacking Laptop:** escaneo por radio, mismo patrón que `/waterframes audit in_range`.
- **Comerciales y broadcast:** la feature más invasiva. Falta definir cómo se autentica el broadcast del dueño del mod
  y cómo se restaura lo que se veía.
- **Interferencias:** Pale Garden y Creaking Heart no existen en 1.21.1 ni 1.20.1, sí desde 1.21.4.
  El Nether sí es posible.
- **Redstone modular** (acciones por señal) y **comparador multi-modo** (tiempo o posición de playlist).
- **Recetas más difíciles**, **advancements** (no hay ninguno, la carpeta es `data/waterframes/advancement/`),
  **editar en el inventario** (data component aplicado al colocar), **Create contraptions**, **permisos por
  display** (hoy `player_uuid` solo audita), pestaña **Aspects**.

**Rechazado o no prometido:** baterías wireless, CC:Tweaked, reproducción fuera del hilo principal, earbuds (otro mod),
integración propia con SPR.

## 4. Posibles arreglos

### 4.1 Seguridad
1. **Admin por nombre.** `WaterFramesConfig.isOwner` y `WaterFramesCommand.hasPermissions` (copia duplicada) dan
   admin a `SrRapero720`/`SrRaapero720` en cualquier servidor. En un servidor offline-mode cualquiera puede usar ese
   nombre y obtiene `edit url`, `give` y `/playvideo` para todos. El CODE-MAP lo marca "kept on purpose".
   - Inferencia, no verificado: con `edit url` o `/playvideo` puede poner `file://host/share/x`, y cada cliente Windows
     que lo vea intentaría conectarse a ese share SMB (fuga de hash NTLM).
   - Opciones: aplicarlo solo con `server.usesAuthentication()`, o quitarlo. Que el comando use `isOwner`.
2. **Sin filtro de sitios del servidor.** La whitelist propia se borró y las listas de WaterMedia son por cliente y
   apagadas por defecto. Depende de la sync de config de waterconfig.
3. **Uploads sin moderación.** `water://remote|global` cuenta como link: cualquier jugador con `allowSaving` lo
   pone. Falta decidir la política.

### 4.2 Bugs y faltantes
4. **#254:** `keepsRendering()` solo lo lee `DisplayRenderer`. Opciones: que `DisplayTile.requestDisplay` tampoco
   abra reproductor cuando es false (cambia el "you can still hear videos" del server), o un switch cliente aparte
   que apague todo. Los comentarios del config dicen "Enables the option", "will not render nothing" y
   "not enabled by default because i am tired".
5. **Sin spinner de carga o buffering:** `DisplayRenderer` tiene el TODO y `getLoadingBox`, falta la textura.
6. **Iconos sin arte:** columna 7 del atlas (`icon_saturation`, `icon_overlay_alpha`, `icon_video_quality`,
   `icon_audio_quality`) no dibuja nada.
7. **Fabric:** el redstone dust no se dobla hacia el display, el remoto no tumba escudos, el culling es global y los
   permisos caen a niveles de op.
8. **Upstream WaterMedia:** F3+T mata el audio de los displays. Los sinks estéreo y las pistas de audio no están
   validados en juego por WaterMedia (su pendiente H16).

### 4.3 WaterUI
9. `ParentList`: una fila que falla al construirse filtra sus disposables, y `submit` es O(n²) en listas grandes.
10. Un `component` vivo ignora `translatable:` (atrasado frente al spec §4).
11. `Palette.argb` trunca el alpha (`0.5f` da 127).
12. `Store.baked()` se traga las excepciones de los suppliers.
13. `WaterScreen.clear()` no libera widgets de media añadidos por código.
14. `AbstractParent.add()` no despega al hijo de su padre anterior.
15. Ciclos de paquetes: `core.DebugOverlay`, `layout.ParentList` y `format`.
16. `ItemSlot` dentro de una fila de `ParentList` no recibe clics. `Dropdown` bajo un ancestro escalado pinta mal su
    lista.
17. Propuestas sin hacer: `aspect` en `Thumbnail`, `textAlign` en `Text`, colapso de `Text` vacío, tag `SlotGrid`.
18. El preset `MINECRAFT` del spec solo existe como `themes/minecraft.ui.json`.

### 4.4 Limpieza
19. `display_preview.ui`: ningún código lo carga desde `ef468aa`. Borrarlo o volver a cablearlo.
20. Assets de `golden_projector` (blockstate, 2 modelos, 2 texturas) sin bloque registrado.
21. 22 comentarios citan códigos de una auditoría que ya no existe (`(H4)`, `(M7)`, `(L5)`, `(S7)`):
    `DisplayScreen`, `SearchScreen`, `UploadScreen`, `SourceRow`, `UrlField`, `AbstractParent`, `Element`,
    `ParentLinear`, `ParentList`, `Button`, `Thumbnail`.
22. 17 clases Java dividen secciones con banners `// ====` o `// ---- X ----`, que tu ruleset prohíbe.
23. 20 javadocs de `waterui` citan `UI-SPEC.md §n`: quedarán viejos con la reescritura (`WATERUI.md`).
24. Carpetas sin uso: `run/` (824 MB, mundos de la era de un solo loader, ignorada por git) y `libs/` (152 MB,
    binarios 3.0.0 de antes de JitPack, sin trackear ni ignorar).

### 4.5 README (es la descripción de CurseForge y Modrinth)
25. Links rotos: `wwww.curseforge.com` (4 w) y `discord.com/cuYAzzZ` (debe ser `discord.gg`).
26. FAQ "try installing VLC" obsoleta, v3 usa FFmpeg.
27. Contenido incompleto: falta TV Box, Fabric, playlists, subida de archivos, audio 3D y comandos de video.
    La condición "porting it to FABRIC" ya no aplica.
28. Faltan traductores: francés (BaptisteAngot, Mazabouli), polaco (Fhilips613), chino tradicional (yichifauzi).
29. `README_old` tenía los videos de showcase (inglés y español), se pueden recuperar.

### 4.6 Traducciones (`en_us` tiene 181 claves)
30. Faltan: `es_mx` 55, `pl_pl` 63, `fr_fr` y `pt_br` 68, `ja_jp`, `ru_ru`, `uk_ua` y `zh_cn` 72, `zh_tw` 90.
31. Claves obsoletas: `ja_jp` 3 y `zh_tw` 5 (`gui.reload.all`, `gui.reload.all.warning`, `gui.render_behind`, y en
    `zh_tw` también `gui.resize_x`/`gui.resize_y`).

## 5. Ideas de diseño

**UI dentro del mundo (WaterUI sobre un display):** la única vía viable es render a textura (FBO) solo cuando el
árbol cambia. Dibujar directo en el BER rompe el scissor y el batching.
- Acoplamientos: `GuiGraphics.applyScissor` es privado y usa el tamaño de la ventana (hace falta una subclase con
  scissor propio), `WaterScreen extends Screen`, `InputText` envuelve `EditBox` y `Cursors` usa GLFW.
- Primer hito: un `Panel` sin `WaterScreen` con contenido estático (sin scroll ni texto editable), dibujado al FBO y
  pintado en el quad del display. El clic va por raycast, UV y mouse virtual.
- Riesgos: resolución del FBO, Iris (no verificado) y el teclado para `InputText`.

## 6. Archivos en `notas/`

- **Siguen:** `UI-SPEC.md` (spec normativo, no se edita sin tu permiso), `UI-OUTSPEC.md` (comportamiento por
  integrar al spec) y `WATERUI.md` (tu borrador de reescritura).
- **Borrados:** las 8 notas de la cabecera. Copia en `C:\Users\J-RAP\AppData\Local\Temp\waterframes-notas-backup-2026-12-19.tar`.
