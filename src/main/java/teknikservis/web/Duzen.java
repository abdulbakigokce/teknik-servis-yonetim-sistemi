package teknikservis.web;

import static teknikservis.web.Html.doldur;

import java.util.List;
import teknikservis.model.Kullanici;
import teknikservis.model.Rol;
import teknikservis.model.ServisOzet;

/** Bütün sayfaların ortak düzeni ve birden çok sayfada kullanılan parçalar. */
public final class Duzen {
    private static final String[] DURUMLAR = {"Bekliyor", "İnceleniyor", "Tamir Ediliyor", "Tamamlandı", "Teslim Edildi"};

    private Duzen() { }

    static String sayfa(Istek i, String baslik, String icerik) {
        Kullanici k = i.kullanici();
        return doldur("""
                <!DOCTYPE html>
                <html lang="tr">
                <head>
                    <meta charset="utf-8">
                    <meta name="viewport" content="width=device-width, initial-scale=1">
                    <title>{baslik} · Teknik Servis</title>
                    <link rel="icon" href="/simge.svg" type="image/svg+xml">
                    <link rel="stylesheet" href="/site.css">
                </head>
                <body>
                {!menu}
                <main class="{sinif}">
                {!bildirim}
                {!icerik}
                </main>
                <script src="/site.js"></script>
                </body>
                </html>
                """, "baslik", baslik, "menu", k == null ? "" : menu(i, k), "sinif", k == null ? "tek" : "",
                "bildirim", k == null ? "" : i.oturum().bildirimHtml(), "icerik", icerik);
    }

    private static String menu(Istek i, Kullanici k) {
        StringBuilder m = new StringBuilder(baglanti(i, "/", "Ana Sayfa"));
        switch (k.rol()) {
            case MUSTERI -> m.append(baglanti(i, "/Cihazlarim", "Cihazlarım"))
                    .append(baglanti(i, "/Servisler", "Servis Kayıtlarım"));
            case TEKNISYEN -> m.append(baglanti(i, "/Servisler", "İşlerim"));
            default -> m.append(baglanti(i, "/Servisler", "Servis Kayıtları"))
                    .append(baglanti(i, "/Musteriler", "Müşteriler"))
                    .append(baglanti(i, "/Cihazlar", "Cihazlar"));
        }
        if (k.rol() == Rol.YONETICI)
            m.append(baglanti(i, "/Personel", "Personel")).append(baglanti(i, "/Raporlar", "Raporlar"));
        return doldur("""
                <aside class="yan">
                    <a class="marka" href="/"><img src="/simge.svg" alt="" width="30" height="30"> Teknik Servis</a>
                    <nav aria-label="Ana menü">{!baglantilar}</nav>
                    <div class="kisi">
                        <strong>{ad}</strong>
                        <span>{rol}</span>
                        <a href="/Hesabim">Şifre değiştir</a>
                        <form method="post" action="/Cikis">{!kod}<button class="baglanti">Çıkış yap</button></form>
                    </div>
                </aside>
                """, "baglantilar", m, "ad", k.adSoyad(), "rol", k.rol().ad, "kod", formKodu(i));
    }

    private static String baglanti(Istek i, String adres, String ad) {
        String yol = i.yol();
        boolean secili = yol.equals(adres) || (!adres.equals("/") && yol.startsWith(adres + "/"));
        return doldur("<a class=\"{sinif}\" href=\"{adres}\">{ad}</a>",
                "sinif", secili ? "secili" : "", "adres", adres, "ad", ad);
    }

    /** Her POST formunda bulunması gereken gizli alan. */
    public static String formKodu(Istek i) {
        return doldur("<input type=\"hidden\" name=\"formKodu\" value=\"{kod}\">", "kod", i.oturum().formKodu);
    }

    /** Onay sorup gönderen küçük "Sil" formu. */
    public static String silFormu(Istek i, String adres, String soru) {
        return doldur("""
                <form method="post" action="{adres}" data-onay="{soru}">{!kod}<button class="baglanti sil">Sil</button></form>
                """, "adres", adres, "soru", soru, "kod", formKodu(i));
    }

    /** Servisin beş aşamasını gösteren çizgi. */
    public static String durumCizgisi(int durumId) {
        StringBuilder s = new StringBuilder(doldur("<ol class=\"cizgi\" aria-label=\"Servis durumu: {ad}\">",
                "ad", DURUMLAR[durumId - 1]));
        for (int n = 1; n <= DURUMLAR.length; n++) {
            String sinif = n < durumId || durumId == DURUMLAR.length ? "gecti" : n == durumId ? "simdi" : "";
            s.append(doldur("<li class=\"{sinif}\">{ad}</li>", "sinif", sinif, "ad", DURUMLAR[n - 1]));
        }
        return s.append("</ol>").toString();
    }

    public static String servisTablosu(Kullanici k, List<ServisOzet> liste) {
        boolean musteri = k.rol() == Rol.MUSTERI;
        StringBuilder satirlar = new StringBuilder();
        for (ServisOzet s : liste)
            satirlar.append(doldur("""
                    <tr>
                        <td><a class="no" href="/Servisler/Detay/{id}">#{id}</a></td>
                        {!musteri}
                        <td>{cihaz}<small>{tur}</small></td>
                        <td class="uzun">{ariza}</td>
                        <td>{teknisyen}</td>
                        <td class="tarih">{gelis}</td>
                        <td><span class="durum d{durumId}">{durum}</span></td>
                        <td class="sag">{ucret}</td>
                    </tr>
                    """, "id", s.id(), "musteri", musteri ? "" : "<td>" + Html.kacis(s.musteri()) + "</td>",
                    "cihaz", s.cihazAdi(), "tur", s.tur(), "ariza", s.ariza(),
                    "teknisyen", s.teknisyen() == null ? "Atanmadı" : s.teknisyen(), "gelis", Html.gun(s.teslimAlma()),
                    "durumId", s.durumId(), "durum", s.durum(), "ucret", Html.para(s.toplamUcret())));
        return doldur("""
                <div class="tablo-kap"><table>
                <thead><tr><th>No</th>{!musteri}<th>Cihaz</th><th>Arıza</th><th>Teknisyen</th><th>Geliş</th><th>Durum</th><th class="sag">Ücret</th></tr></thead>
                <tbody>{!satirlar}</tbody>
                </table></div>
                """, "musteri", musteri ? "" : "<th>Müşteri</th>", "satirlar", satirlar);
    }
}
