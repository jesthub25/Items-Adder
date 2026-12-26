package com.jestron.ozelesya.icerik;

import com.jestron.ozelesya.util.Aralik;

import java.util.ArrayList;
import java.util.List;

/** Ozel blok ayarlari. */
public final class BlokTanim {

    public enum Alet {
        KAZMA("_PICKAXE"), BALTA("_AXE"), KUREK("_SHOVEL"), CAPA("_HOE"), KILIC("_SWORD");

        public final String sonEk;

        Alet(String sonEk) {
            this.sonEk = sonEk;
        }
    }

    public static final class Dusen {
        /** ozel esya id'si (ns:ad) ya da vanilla materyal adi */
        public final String esya;
        public final Aralik adet;
        public final double sans;
        public final boolean servet;

        public Dusen(String esya, Aralik adet, double sans, boolean servet) {
            this.esya = esya;
            this.adet = adet;
            this.sans = sans;
            this.servet = servet;
        }
    }

    public int kod;
    /** yuz -> doku; tek doku icin hepsi ayni. Sira MantarDurum.YUZLER */
    public String[] dokular;
    /** hazir blok modeli (dokular yerine) */
    public String model;
    /** 0 = mantar blogunun kendi hizi */
    public double sertlik;
    public Alet alet;
    /** 0 herhangi, 1 tas, 2 demir, 3 elmas, 4 netherit */
    public int aletSeviye;
    /** null = kendisini dusurur */
    public List<Dusen> dusenler;
    public boolean ipeksi = true;
    public Aralik xp = Aralik.SIFIR;
    public boolean patlamayaDayanikli;
    public String koymaSesi = "block.stone.place";
    public String kirmaSesi = "block.stone.break";

    // cevher uretimi
    public int damarSayisi;
    public Aralik damarBoyu = Aralik.BIR;
    public int uretimMinY;
    public int uretimMaxY;
    public List<String> yerine = new ArrayList<>();
}
