package com.fakeoneui;

/** Paramètres visuels d'un lanceur. Ajouter d'autres skins (Pixel, Xiaomi...) ici. */
public class Skin {
    public String name, carrier;
    public int signalBars = 3, signalMax = 4;
    public String network = "5G";
    public String pin = "1108";

    public static Skin samsung() {
        Skin s = new Skin();
        s.name = "Samsung One UI";
        s.carrier = "SFR";
        return s;
    }
}
