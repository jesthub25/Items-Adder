# ÖzelEşya

Minecraft sunucusuna **özel eşya, blok, mobilya ve emoji** ekler; kaynak paketini kendisi üretip oyunculara gönderir.
ItemsAdder tarzında, sıfırdan yazılmıştır; ItemsAdder'ın kodunu, dosyalarını veya formatını kullanmaz.

**Sürüm:** Spigot / Paper / Purpur 1.16.5 – 1.21.11 · Java 8+ · NMS yok

## Kurulum

1. [Releases](https://github.com/jesthub25/Items-Adder/releases) sayfasından `OzelEsya-x.y.z.jar` dosyasını `plugins` klasörüne koyun, sunucuyu açın.
2. `8163` TCP portunu dışarıya açın. Port açamıyorsanız `config.yml` içinde `mod: HARICI` yapıp `plugins/OzelEsya/cikti/paket.zip` dosyasını bir siteye yükleyin, linkini yazın.
3. Proxy (Velocity/Bungee) veya TCPShield varsa `gonderim.dahili.adres` satırına sunucunun gerçek IP'sini yazın.
4. Oyunda `/oe menu`.

## İçerik ekleme

```
plugins/OzelEsya/
├─ icerik/<paket>/*.yml               tanımlar
├─ icerik/<paket>/textures/item/      eşya dokuları (.png)
├─ icerik/<paket>/textures/block/     blok dokuları
├─ icerik/<paket>/textures/font/      emoji görselleri
├─ icerik/<paket>/models/             Blockbench modelleri (.json)
├─ icerik/<paket>/sounds/             sesler (.ogg)  →  "<paket>:ad"
├─ paket-ekle/                        başka resource pack'ler (zip); otomatik birleştirilir
├─ cikti/paket.zip                    üretilen paket
└─ veri/kimlikler.txt                 kalıcı numaralar — SİLMEYİN
```

En kısa eşya:

```yaml
esyalar:
  zumrut_kilic:
    isim: "&aZümrüt Kılıç"
    materyal: DIAMOND_SWORD
    doku: zumrut_kilic
```

Blok, mobilya, beceri, tarif ve emoji için `icerik/ornek/esyalar.yml` dosyasına bakın; her seçenek orada açıklamalı.
Değişiklikten sonra `/oe yenile`. Hatalı kayıt atlanır, geri kalanı çalışır; sorunlar `/oe kontrol` ile görülür.

**Eylemler:** `mesaj` `bar` `baslik` `komut` `konsol` `ses` `efekt` `partikul` `can` `aclik` — ör. `"efekt: SPEED 4 2"` (saniye, seviye)

### Vuruşta özel saldırı

```yaml
    etkilesim:
      vurus:
        yetenek: zeus     # odin loki kratos poseidon medusa minotor zeus ares
        sans: 5           # yüzde
        hasar: 6          # 2 = 1 kalp
        bekleme: 3        # saniye
```

## Komutlar

| Komut | Açıklama | İzin |
|---|---|---|
| `/oe menu [kategori]` | İçerik menüsü | `ozelesya.menu` |
| `/oe ver <oyuncu> <eşya> [adet]` | Eşya ver | `ozelesya.ver` |
| `/oe liste`, `/oe bilgi` | Tüm eşyalar / eldeki eşya | `ozelesya.menu` |
| `/oe emoji` | Emoji listesi | `ozelesya.emoji` (herkes) |
| `/oe paket olustur\|gonder\|durum` | Kaynak paketi | `ozelesya.paket` |
| `/oe yenile`, `kontrol`, `onar` | Yönetim | `ozelesya.yonetim` |

PlaceholderAPI: `%ozelesya_emoji_kalp%`, `%ozelesya_eldeki%`

## Bilinmesi gerekenler

- Özel bloklar mantar bloklarının doğada oluşmayan durumlarını kullanır. Mantar bloğuyla **elle** yapılmış yapılarda bazı iç yüzler farklı görünebilir; bu yalnız görüntüdür, o bloklar özel sayılmaz.
- Özel blok dokusu saydam olamaz. Yay, arbalet, kalkan, zırh gibi modeli özel materyaller temel materyal olamaz.
- WorldEdit ile **kopyalanan** özel bloğun yalnız görüntüsü taşınır.
- Kazma çatlağı 1.20 ve üstü sunucuda görünür; eski sürümde süre çalışır, çatlak görünmez.
- Folia desteklenmez.

## Geliştiriciler

```java
ItemStack i = OzelEsyaAPI.esya("ornek:yakut", 1);
String id   = OzelEsyaAPI.kimlik(i);      // "ornek:yakut"
String blok = OzelEsyaAPI.blok(block);    // özel değilse null
String s    = OzelEsyaAPI.emoji("Selam :kalp:");
```

Derleme: `mvn clean package`. Her push'ta eklenti 13 gerçek sunucuda bot oyuncuyla denenir (`e2e/run.js`).
