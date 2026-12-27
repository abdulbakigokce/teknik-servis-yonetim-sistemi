package teknikservis.sayfa;

import static teknikservis.web.Html.doldur;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import teknikservis.model.Cihaz;
import teknikservis.model.Musteri;
import teknikservis.model.Secenek;
import teknikservis.veri.CihazDeposu;
import teknikservis.veri.MusteriDeposu;
import teknikservis.web.Duzen;
import teknikservis.web.Html;
import teknikservis.web.Istek;

/** Cihaz ekleme, listeleme, arama, güncelleme, silme ve müşterinin kendi cihazları. */
public class CihazSayfasi {
    private final CihazDeposu cihazlar;
    private final MusteriDeposu musteriler;

    public CihazSayfasi(CihazDeposu cihazlar, MusteriDeposu musteriler) {
        this.cihazlar = cihazlar;
        this.musteriler = musteriler;
    }

    public void listele(Istek i) throws IOException, SQLException {
        String q = i.sorgu("q");
        Integer tur = Istek.sayi(i.sorgu("tur"));
        List<Cihaz> liste = cihazlar.listele(q, tur);
        StringBuilder satirlar = new StringBuilder();
        for (Cihaz c : liste)
            satirlar.append(doldur("""
                    <tr>
                        <td>{cihaz}</td><td>{tur}</td><td>{seri}</td><td>{musteri}</td><td class="sag">{servis}</td>
                        <td class="islem"><a href="/Cihazlar/Form/{id}">Düzenle</a> {!sil}</td>
                    </tr>
                    """, "id", c.id(), "cihaz", c.cihazAdi(), "tur", c.tur(), "seri", c.seriNo(), "musteri", c.musteri(),
                    "servis", c.servisSayisi(), "sil", Duzen.silFormu(i, "/Cihazlar/Sil/" + c.id(),
                            c.cihazAdi() + " (" + c.seriNo() + ") silinsin mi?")));
        String tablo = liste.isEmpty() ? "<p class=\"bos\">Eşleşen cihaz yok.</p>" : doldur("""
                <div class="tablo-kap"><table>
                <thead><tr><th>Cihaz</th><th>Tür</th><th>Seri no</th><th>Müşteri</th><th class="sag">Servis</th><th></th></tr></thead>
                <tbody>{!satirlar}</tbody></table></div>
                """, "satirlar", satirlar);
        i.sayfa("Cihazlar", doldur("""
                <header class="ust"><h1>Cihazlar</h1><a class="dugme" href="/Cihazlar/Form">Cihaz ekle</a></header>
                <form class="suzgec" role="search">
                    <input type="search" name="q" value="{q}" placeholder="Marka, model, seri no veya müşteri" aria-label="Cihaz ara">
                    <select name="tur" aria-label="Cihaz türü"><option value="">Bütün türler</option>{!turler}</select>
                    <button class="dugme ikincil">Ara</button>
                </form>
                {!tablo}
                """, "q", q, "turler", Html.secenekler(cihazlar.turler(), tur), "tablo", tablo));
    }

    public void form(Istek i) throws IOException, SQLException {
        if (!i.noVar()) {
            formGoster(i, new Cihaz(0, 0, 0, "", "", "", null, null, 0), List.of());
            return;
        }
        Optional<Cihaz> c = cihazlar.getir(i.no(0));
        if (c.isEmpty()) i.bulunamadi();
        else formGoster(i, c.get(), List.of());
    }

    public void kaydet(Istek i) throws IOException, SQLException {
        Integer musteri = Istek.sayi(i.form("musteriId"));
        Integer tur = Istek.sayi(i.form("turId"));
        Cihaz c = new Cihaz(i.noVar() ? i.no(0) : 0, musteri == null ? 0 : musteri, tur == null ? 0 : tur,
                i.form("marka"), i.form("model"), i.form("seriNo").toUpperCase(Locale.ROOT), null, null, 0);

        List<String> hatalar = new ArrayList<>();
        if (c.musteriId() == 0) hatalar.add("Müşteri seçin.");
        if (c.turId() == 0) hatalar.add("Cihaz türü seçin.");
        Denetim.zorunlu(hatalar, c.marka(), "Marka", 40);
        Denetim.zorunlu(hatalar, c.model(), "Model", 60);
        Denetim.zorunlu(hatalar, c.seriNo(), "Seri numarası", 50);

        if (hatalar.isEmpty()) {
            String hata = Istek.dene(() -> {
                if (i.noVar()) cihazlar.guncelle(c);
                else cihazlar.ekle(c);
            });
            if (hata == null) {
                i.oturum().bildir(i.noVar() ? "Cihaz güncellendi." : "Cihaz eklendi.", null);
                i.yonlendir("/Cihazlar");
                return;
            }
            hatalar.add(hata);
        }
        formGoster(i, c, hatalar);
    }

    public void sil(Istek i) throws IOException, SQLException {
        i.yapVeDon(() -> cihazlar.sil(i.no(0)), "Cihaz silindi.", "/Cihazlar");
    }

    private void formGoster(Istek i, Cihaz c, List<String> hatalar) throws IOException, SQLException {
        String baslik = i.noVar() ? "Cihazı düzenle" : "Cihaz ekle";
        List<Secenek> kisiler = new ArrayList<>();
        for (Musteri m : musteriler.listele("")) kisiler.add(new Secenek(m.id(), m.adSoyad() + " (" + m.telefon() + ")"));
        StringBuilder markalar = new StringBuilder();
        for (Secenek m : cihazlar.markalar()) markalar.append(doldur("<option value=\"{ad}\"></option>", "ad", m.ad()));
        i.sayfa(baslik, doldur("""
                <h1>{baslik}</h1>
                <form method="post" class="form">{!kod}
                    {!hatalar}
                    <label>Müşteri <select name="musteriId" required><option value="">Seçin</option>{!musteriler}</select></label>
                    <div class="iki">
                        <label>Cihaz türü <select name="turId" required><option value="">Seçin</option>{!turler}</select></label>
                        <label>Marka <input name="marka" value="{marka}" list="markalar" maxlength="40" required><small>Listede yoksa yazın, yeni marka olarak eklenir.</small></label>
                        <label>Model <input name="model" value="{model}" maxlength="60" required></label>
                        <label>Seri no <input name="seriNo" value="{seri}" maxlength="50" required></label>
                    </div>
                    <datalist id="markalar">{!markalar}</datalist>
                    <div class="form-alt"><button class="dugme">Kaydet</button><a href="/Cihazlar">Vazgeç</a></div>
                </form>
                """, "baslik", baslik, "kod", Duzen.formKodu(i), "hatalar", Html.hatalar(hatalar),
                "musteriler", Html.secenekler(kisiler, c.musteriId()), "turler", Html.secenekler(cihazlar.turler(), c.turId()),
                "marka", c.marka(), "model", c.model(), "seri", c.seriNo(), "markalar", markalar));
    }

    /** Müşterinin kendi cihazları (salt okunur). */
    public void cihazlarim(Istek i) throws IOException, SQLException {
        List<Cihaz> liste = cihazlar.musterinin(i.kullanici().id());
        StringBuilder satirlar = new StringBuilder();
        for (Cihaz c : liste)
            satirlar.append(doldur("""
                    <tr><td><a href="/Servisler?q={aranan}">{cihaz}</a></td><td>{tur}</td><td>{seri}</td><td class="sag">{servis}</td></tr>
                    """, "aranan", URLEncoder.encode(c.seriNo(), StandardCharsets.UTF_8), "cihaz", c.cihazAdi(),
                    "tur", c.tur(), "seri", c.seriNo(), "servis", c.servisSayisi()));
        i.sayfa("Cihazlarım", "<h1>Cihazlarım</h1>" + (liste.isEmpty()
                ? "<p class=\"bos\">Adınıza kayıtlı cihaz yok.</p>"
                : doldur("""
                <div class="tablo-kap"><table>
                <thead><tr><th>Cihaz</th><th>Tür</th><th>Seri no</th><th class="sag">Servis sayısı</th></tr></thead>
                <tbody>{!satirlar}</tbody></table></div>
                """, "satirlar", satirlar)));
    }
}
