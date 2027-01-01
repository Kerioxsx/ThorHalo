package com.antonio.thorhalo.ui;

import java.util.HashMap;
import java.util.Map;

/** Spanish for the dashboard. Anything not listed (game and app names, numbers) stays as it is. */
final class Lang {
    private static final Map<String, String> ES = new HashMap<>();

    static {
        String[] t = {
            "Mode", "Modo", "Tasks", "Tareas", "Home", "Inicio", "Presets", "Ajustes", "Stats", "Datos",
            "Edit", "Editar", "Dual Screen", "Dos pantallas", "Top only", "Solo arriba",
            "Bottom only", "Solo abajo", "Swap Screens", "Cambiar", "Brightness", "Brillo",
            "Volume & fan", "Volumen y ventilador", "Both", "Ambas", "screens", "pantallas", "Top", "Arriba",
            "Bottom", "Abajo", "Stick LED", "LED", "Fan speed", "Ventilador", "unavailable", "no disponible",
            "Tap to confirm", "Toca otra vez", "Tap again to confirm", "Toca otra vez",
            "Top screen", "Pantalla superior", "Bottom screen", "Pantalla inferior", "Move", "Mover",
            "Close", "Cerrar", "Confirm?", "\u00BFSeguro?", "Clear all", "Cerrar todo",
            "Nothing else is running", "No hay nada m\u00E1s abierto", "Tasks need access", "Falta permiso",
            "Performance Mode", "Rendimiento", "Handle Style", "Estilo de control", "Focus Mode", "Enfoque",
            "Fan Mode", "Ventilador", "Standard", "Normal", "Medium", "Medio", "High Performance", "M\u00E1ximo",
            "Off", "Apagado", "Quiet", "Silencio", "Smart", "Autom\u00E1tico", "Sport", "Deporte",
            "Custom", "Manual", "Auto-lock", "Autom\u00E1tico", "Standard Style", "Estilo Odin",
            "Xbox Style", "Estilo Xbox", "Ban On Use", "Desactivado",
            "No cooling \u2014 the device can overheat", "Sin ventilador puede sobrecalentarse",
            "Turns off the built-in gamepad", "Apaga el control integrado",
            "Standard Performance", "Rendimiento normal", "Medium Performance", "Rendimiento medio",
            "Clean Memory", "Limpiar memoria", "Direct Power", "Energ\u00EDa directa", "Vibration", "Vibraci\u00F3n",
            "Ambient LED", "Luz ambiental", "Force Landscape", "Forzar horizontal", "Dark", "Oscuro",
            "Stay Awake", "No suspender", "Do Not Disturb", "No molestar", "Screenshot", "Captura",
            "80% Charge Limit", "Carga al 80%", "Mouse Mode", "Modo rat\u00F3n", "Airplane Mode", "Modo avi\u00F3n",
            "Record top screen", "Grabar pantalla", "Stop recording", "Detener", "Heat Guard", "Antical\u00F3r",
            "Bottom Touch Lock", "Bloquear toque", "Mic Muted", "Micr\u00F3fono apagado", "Mic On", "Micr\u00F3fono",
            "Screen Cast", "Transmitir", "Key Mapper", "Mapeo de botones", "Double-tap Home", "Doble toque Inicio",
            "Quiet Mode", "Ventilador bajo", "Smart Mode", "Ventilador auto", "Sport Mode", "Ventilador alto",
            "Fan Off", "Sin ventilador", "Custom Fan", "Ventilador manual",
            "Panel locked", "Panel bloqueado", "Press and hold to unlock", "Mant\u00E9n para desbloquear",
            "Show, hide or move toggles up", "Mostrar, ocultar o subir", "Shown", "Visible", "Hidden", "Oculto",
            "Cool", "Fresco", "Balanced", "Equilibrado", "Max", "M\u00E1ximo", "Revert", "Deshacer",
            "Put settings back", "Volver a como estaba", "Rest & cool down", "Descansar y enfriar",
            "CPU temp", "Temp. CPU", "GPU temp", "Temp. GPU", "Battery temp", "Temp. bater\u00EDa",
            "Skin temp", "Temp. carcasa", "GPU load", "Uso GPU", "RAM used", "RAM en uso", "Battery", "Bater\u00EDa",
            "Time left", "Restante", "Session", "Sesi\u00F3n", "Watts", "Vatios",
            "PRESET SESSION FOR", "AJUSTES PARA", "PRESETS", "AJUSTES", "No preset session running", "Ning\u00FAn juego activo",
            "Collecting\u2026", "Midiendo\u2026", "No quick toggles available", "No hay botones", "FAN", "AIRE",
            "tap to change", "tocar", "CURRENT FPS", "FPS ACTUALES", "REAL FPS (EST.)", "FPS REALES (APROX.)",
            "WITH FRAME GEN", "CON FRAME GEN", "FRAME GEN OFF", "SIN FRAME GEN", "60 HZ MODE", "MODO 60 HZ",
            "120 HZ MODE", "MODO 120 HZ",
        };
        for (int i = 0; i + 1 < t.length; i += 2) ES.put(t[i], t[i + 1]);
    }

    static String es(String s) {
        String v = ES.get(s);
        return v == null ? s : v;
    }
}
