# .- (Luau UI Android)

App Android qui s'utilise comme un jeu : **paysage (landscape), 100% grise**, avec une UI Luau rendue en natif.

L'UI actuelle (`ui.lua`) utilise l'**API native `UI.*` de l'app** (sans WindUI). L'API **WindUI** ([Footagesus/WindUI](https://github.com/Footagesus/WindUI)) reste également supportée en alternative.

Au lancement, l'app télécharge et exécute **uniquement** le script [`ui.lua`](ui.lua) depuis le raw :

```
https://raw.githubusercontent.com/imfliby/.-/refs/heads/main/ui.lua
```

Aucun script embarqué, aucun fallback : si le raw est inaccessible, un écran d'erreur gris avec bouton « Réessayer » s'affiche.

## Fonctionnement

1. L'app fetch le raw de `ui.lua` (lien unique ci-dessus)
2. Elle exécute le script avec un interpréteur Lua embarqué (LuaJ) + une réimplémentation de l'API WindUI en Kotlin
3. L'UI est rendue en natif Android, tout en gris (toutes les couleurs du script sont désaturées)

La fenêtre est **draggable**, il y a un bouton flottant **OPEN/CLOSE** (lui aussi draggable), des animations de tap, et le mode plein écran immersif.

## API UI native `UI.*` (sans WindUI)

C'est l'API utilisée par le `ui.lua` actuel (script « NEXUS ») : fond animé de particules grises, titre lumineux pulsant, onglets, effets flash/shake, notifications.

```lua
local app = UI.create{ Title = "N E X U S", Subtitle = "sous-titre" }

app:particles(45)      -- nombre de particules (0-300)
app:speed(1.5)         -- vitesse des particules (0-5)
app:flash()            -- flash plein écran
app:shake()            -- secousse de l'écran
app:setFlash(true)     -- flash automatique sur les boutons
app:notify("message")  -- notification en haut de l'écran
app:exit()             -- ferme l'app

local page = app:tab("Accueil")          -- nouvel onglet
page:label("Texte", 22)                  -- label (taille optionnelle)
page:button{ Text = "Go", Glyph = "▶", Callback = function() app:notify("ok") end }
page:toggle{ Text = "Activer", Value = true, Callback = function(v) end }
page:slider{ Text = "Volume", Min = 0, Max = 100, Default = 50, Step = 1, Callback = function(v) end }
local box = page:panel{ Title = "SECTION" }  -- panneau (mêmes éléments à l'intérieur)
page:divider()                           -- ligne de séparation
page:space(1)                            -- espace vertical
```

Tous les appels fonctionnent en notation point ou deux-points (`app.notify("x")` ou `app:notify("x")`).

## API WindUI supportée

- `WindUI:CreateWindow{Title, Author, Icon, ...}` → `Window`
- `WindUI:Notify{Title, Content/Desc, Duration, CanClose}`
- `WindUI:Popup{...}` / `WindUI:Dialog{...}` (avec `Buttons`)
- `Window:Tab{Title, Desc, Icon, ...}`
- `Window:Section{Title}` (avec `:Tab` imbriqués)
- `Window:Tag{Title, ...}`, `Window:Destroy()`, `Window:SelectTab(tab)`
- `Window.ConfigManager` (stub fonctionnel : `AllConfigs`, `Config`, `CreateConfig`...)
- Éléments : `Button` (avec `:Highlight()`), `Toggle` (`:Set`), `Slider` (`:Set`, `Value={Min,Max,Default}`, `Step`, `IsTextbox`), `Input` (`:Set`, `Type="Textarea"`, `Placeholder`), `Dropdown` (`:Refresh`, `:Select`, `Multi`, `AllowNone`, valeurs string ou table avec `Divider`), `Paragraph` (`Image`, `Thumbnail`, `Buttons`, `TextSize`, `Justify`), `Keybind`, `Colorpicker`/`ColorPicker`, `Code`, `Divider`, `Space{Columns}`, `Image`, `ProgressBar`, `Section` (avec `Box`, `Opened`), `Group`
- Globals Roblox/executor shimés : `Color3` (`new`, `fromRGB`, `fromHex`, `fromHSV`), `ColorSequence`, `UDim2`, `UDim`, `Enum`, `game`/`workspace` (stubs), `task` (`spawn`, `defer`, `delay`, `wait`), `cloneref`, `setclipboard`, `writefile`/`readfile`/`isfile`/`isfolder`/`listfolder`, `print`, `identifyexecutor`

## Limitations (sucres Luau)

Le moteur embarqué est du Lua 5.2 :
- `+=`, `-=`, `*=`, `/=`, `%=`, `^=`, `..=` sont transpilés automatiquement
- `continue` et les annotations de types Luau ne sont **pas** supportés
- `task.wait` n'est pas bloquant (rend la main immédiatement)

## Build

La CI GitHub Actions build l'APK automatiquement :

- À chaque push d'un tag `v*` (ex: `v1.0.0`) → build + **GitHub Release** avec l'APK signé (clé debug, installable)
- Manuellement via *Run workflow*

```bash
git tag v1.0.0
git push origin v1.0.0
```

Build local : `./gradlew assembleRelease`
