-- NEXUS — UI 100% grise, construite avec l'API native de l'app (sans WindUI)

local app = UI.create({
    Title = "N E X U S",
    Subtitle = "interface grise • effets • paysage"
})

app:particles(45)

local home = app:tab("Accueil")
home:label("Bienvenue sur NEXUS", 26)
home:button{
    Text = "Lancer la séquence",
    Glyph = "▶",
    Callback = function()
        app:shake()
        app:notify("Séquence lancée !")
    end
}
home:button{
    Text = "Explosion de particules",
    Glyph = "✦",
    Callback = function()
        app:particles(140)
        app:speed(2.2)
        app:notify("140 particules à pleine vitesse")
    end
}
home:button{
    Text = "Retour au calme",
    Glyph = "☾",
    Callback = function()
        app:particles(25)
        app:speed(0.6)
        app:notify("Mode paisible activé")
    end
}

local fx = app:tab("Effets")
local amb = fx:panel{ Title = "AMBIANCE" }
amb:slider{
    Text = "Nombre de particules",
    Min = 0, Max = 200, Default = 45, Step = 5,
    Callback = function(v) app:particles(v) end
}
amb:slider{
    Text = "Vitesse",
    Min = 0, Max = 3, Default = 1, Step = 0.1,
    Callback = function(v) app:speed(v) end
}
amb:toggle{
    Text = "Flash quand on clique un bouton",
    Value = true,
    Callback = function(v) app:setFlash(v) end
}

local info = app:tab("Info")
local box = info:panel{ Title = "NEXUS v1.0" }
box:label("Aucune librairie utilisée : l'UI est construite avec l'API native de l'app.", 13)
box:button{
    Text = "Quitter",
    Glyph = "⏻",
    Callback = function() app:exit() end
}
