package teknikservis.sayfa;

import static teknikservis.web.Html.doldur;

import java.io.IOException;
import java.sql.SQLException;
import java.util.List;
import teknikservis.model.Kullanici;
import teknikservis.model.Rol;
import teknikservis.model.Secenek;
import teknikservis.model.ServisOzet;
import teknikservis.veri.ServisDeposu;
import teknikservis.web.Duzen;
import teknikservis.web.Html;
import teknikservis.web.Istek;

/** Açık servis kayıtları: personel hepsini, teknisyen kendi işlerini, müşteri kendi cihazlarını görür. */
public class AnaSayfa {
    private final ServisDeposu servisler;

    public AnaSayfa(ServisDeposu servisler) {
        this.servisler = servisler;
    }

    public void goster(Istek i) throws IOException, SQLException {
        Kullanici k = i.kullanici();
        List<ServisOzet> acik = servisler.listele(k, "", null, true);
        String icerik = k.rol() == Rol.MUSTERI ? musteri(acik) : calisan(k, acik);
        i.sayfa("Ana Sayfa", icerik);
    }

    private String musteri(List<ServisOzet> acik) {
        StringBuilder s = new StringBuilder("<header class=\"ust\"><h1>Servisteki cihazlarınız</h1></header>");
        for (ServisOzet o : acik)
            s.append(doldur("""
                    <article class="kart">
                        <div class="kart-ust"><h2>{cihaz}</h2><a href="/Servisler/Detay/{id}">Kayıt #{id}</a></div>
                        <p>{ariza}</p>
                        {!cizgi}
                        <p class="soluk">{gun} tarihinde teslim alındı. Şu ana kadarki ücret: <strong>{ucret}</strong></p>
                    </article>
                    """, "cihaz", o.cihazAdi(), "id", o.id(), "ariza", o.ariza(), "cizgi", Duzen.durumCizgisi(o.durumId()),
                    "gun", Html.uzunGun(o.teslimAlma()), "ucret", Html.para(o.toplamUcret())));
        if (acik.isEmpty())
            s.append("<p class=\"bos\">Şu anda serviste cihazınız yok. Eski kayıtlarınız <a href=\"/Servisler\">Servis Kayıtlarım</a> sayfasında.</p>");
        return s.toString();
    }

    private String calisan(Kullanici k, List<ServisOzet> acik) throws SQLException {
        StringBuilder sayaclar = new StringBuilder();
        for (Secenek d : servisler.durumlar()) {
            if (d.id() == ServisOzet.TESLIM_EDILDI) continue;
            long sayi = acik.stream().filter(s -> s.durumId() == d.id()).count();
            sayaclar.append(doldur("<a href=\"/Servisler?durum={id}\"><strong>{sayi}</strong><span class=\"durum d{id}\">{ad}</span></a>",
                    "id", d.id(), "sayi", sayi, "ad", d.ad()));
        }
        return doldur("""
                <header class="ust"><h1>{baslik}</h1>{!ac}</header>
                <div class="sayaclar">{!sayaclar}</div>
                {!tablo}
                """, "baslik", k.rol() == Rol.TEKNISYEN ? "Üzerinizdeki işler" : "Servisteki işler",
                "ac", k.kayitYonetir() ? "<a class=\"dugme\" href=\"/Servisler/Ac\">Servis kaydı aç</a>" : "",
                "sayaclar", sayaclar,
                "tablo", acik.isEmpty() ? "<p class=\"bos\">Açık servis kaydı yok.</p>" : Duzen.servisTablosu(k, acik));
    }
}
