-- Demo affichee tant que ui.lua ne cree pas de fenetre WindUI

WindUI:Notify({
    Title = "Luau UI",
    Content = "ui.lua charge. Demo WindUI affichee.",
    Duration = 4,
})

local Window = WindUI:CreateWindow({
    Title = ".-  |  Luau UI",
    Author = "imfliby",
})

Window:Tag({ Title = "v" .. WindUI.Version, Border = true })

local Main = Window:Tab({ Title = "Main", Icon = "solar:home-2-bold" })
local Other = Window:Tab({ Title = "Other" })

Main:Button({
    Title = "Notifier",
    Desc = "Affiche une notification grise",
    Callback = function()
        WindUI:Notify({ Title = "Bonjour", Content = "Depuis la demo WindUI !" })
    end,
})

Main:Space()

Main:Toggle({
    Title = "Toggle",
    Desc = "Exemple de switch",
    Value = false,
    Callback = function(v)
        print("toggle:", v)
    end,
})

Main:Space()

Main:Slider({
    Title = "Slider",
    Step = 1,
    Value = { Min = 0, Max = 100, Default = 50 },
    Callback = function(v)
        print("slider:", v)
    end,
})

Main:Input({
    Title = "Input",
    Placeholder = "Ecris quelque chose...",
    Callback = function(v)
        print("input:", v)
    end,
})

Main:Dropdown({
    Title = "Dropdown",
    Values = { "Gris", "Grise", "Grisatre" },
    Callback = function(v)
        print("dropdown:", v)
    end,
})

local Sub = Main:Section({ Title = "Sous-section", Box = true, Opened = true })

Sub:Paragraph({
    Title = "WindUI sur Android",
    Desc = "Interface 100% grise, verticale, style jeu. Le script ui.lua est charge depuis le repo.",
})

Other:Button({
    Title = "Ouvrir un popup",
    Callback = function()
        WindUI:Popup({
            Title = "Popup",
            Content = "Exemple de popup WindUI.",
            Buttons = {
                { Title = "Fermer", Variant = "Primary" },
            },
        })
    end,
})

Other:Colorpicker({
    Title = "Colorpicker",
    Default = Color3.fromHex("#808080"),
    Callback = function(c)
        print("color:", c:ToHex())
    end,
})

Other:Keybind({
    Title = "Keybind",
    Value = "G",
    Callback = function(k)
        print("keybind:", k)
    end,
})
