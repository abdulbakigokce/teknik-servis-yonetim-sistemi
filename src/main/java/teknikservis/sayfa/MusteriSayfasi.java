package teknikservis.sayfa;

import static teknikservis.web.Html.doldur;

import java.io.IOException;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import teknikservis.model.Musteri;
import teknikservis.veri.MusteriDeposu;
import teknikservis.web.Duzen;
import teknikservis.web.Html;
import teknikservis.web.Istek;

/** Müşteri ekleme, listeleme, arama, güncelleme ve silme. */
public class MusteriSayfasi {
    private final MusteriDeposu musteriler;

    public MusteriSayfasi(MusteriDeposu musteriler) {
        this.musteriler = musteriler;
    }

    public void listele(Istek i) throws IOException, SQLException {
        String q = i.sorgu("q");
        List<Musteri> liste = musteriler.listele(q);
        StringBuilder satirlar = new StringBuilder();
        for (Musteri m : liste)
            satirlar.append(doldur("""
                    <tr>
                        <td>{ad}</td><td class="tarih">{telefon}</td><td>{eposta}</td><td>{hesap}</td>
                        <td class="sag">{cihaz}</td><td class="tarih">{kayit}</td>
                        <td class="islem"><a href="/Musteriler/Form/{id}">Düzenle</a> {!sil}</td>
                    </tr>
                    """, "id", m.id(), "ad", m.adSoyad(), "telefon", m.telefon(),
                    "eposta", m.eposta() == null ? "—" : m.eposta(), "hesap", m.kullaniciAdi() == null ? "—" : m.kullaniciAdi(),
                    "cihaz", m.cihazSayisi(), "kayit", Html.gun(m.kayitTarihi()),
                    "sil", Duzen.silFormu(i, "/Musteriler/Sil/" + m.id(),
                            m.adSoyad() + " silinsin mi? Varsa giriş hesabı da silinir.")));
        String tablo = liste.isEmpty()
                ? "<p class=\"bos\">" + (q.isEmpty() ? "Henüz müşteri yok." : "Aramanızla eşleşen müşteri yok.") + "</p>"
                : doldur("""
                <div class="tablo-kap"><table>
                <thead><tr><th>Ad soyad</th><th>Telefon</th><th>E-posta</th><th>Hesap</th><th class="sag">Cihaz</th><th>Kayıt</th><th></th></tr></thead>
                <tbody>{!satirlar}</tbody></table></div>
                """, "satirlar", satirlar);
        i.sayfa("Müşteriler", doldur("""
                <header class="ust"><h1>Müşteriler</h1><a class="dugme" href="/Musteriler/Form">Müşteri ekle</a></header>
                <form class="suzgec" role="search">
                    <input type="search" name="q" value="{q}" placeholder="Ad, telefon veya e-posta" aria-label="Müşteri ara">
                    <button class="dugme ikincil">Ara</button>
                </form>
                {!tablo}
                """, "q", q, "tablo", tablo));
    }

    public void form(Istek i) throws IOException, SQLException {
        if (!i.noVar()) {
            formGoster(i, new Musteri(0, "", "", "", null, null, null, null, 0), null, "", List.of());
            return;
        }
        Optional<Musteri> m = musteriler.getir(i.no(0));
        if (m.isEmpty()) i.bulunamadi();
        else formGoster(i, m.get(), m.get().kullaniciAdi(), "", List.of());
    }

    public void kaydet(Istek i) throws IOException, SQLException {
        String mevcutHesap = null;
        if (i.noVar()) {
            Optional<Musteri> eski = musteriler.getir(i.no(0));
            if (eski.isEmpty()) {
                i.bulunamadi();
                return;
            }
            mevcutHesap = eski.get().kullaniciAdi();
        }
        String eposta = i.formYaDaBos("eposta");
        Musteri m = new Musteri(i.noVar() ? i.no(0) : 0, i.form("ad"), i.form("soyad"),
                Denetim.telefonSadelestir(i.form("telefon")), eposta == null ? null : eposta.toLowerCase(Locale.ROOT),
                i.formYaDaBos("adres"), null, null, 0);
        String hesap = mevcutHesap == null ? i.formYaDaBos("hesapAdi") : null;
        String sifre = i.formHam("sifre");

        List<String> hatalar = new ArrayList<>();
        Denetim.zorunlu(hatalar, m.ad(), "Ad", 50);
        Denetim.zorunlu(hatalar, m.soyad(), "Soyad", 50);
        Denetim.telefon(hatalar, m.telefon());
        Denetim.eposta(hatalar, m.eposta());
        Denetim.uzunluk(hatalar, m.adres(), "Adres", 250);
        if (hesap != null) {
            Denetim.hesapAdi(hatalar, hesap);
            Denetim.sifre(hatalar, sifre);
        } else if (mevcutHesap == null && !sifre.isEmpty()) {
            hatalar.add("Hesap açmak için kullanıcı adı da girin.");
        }

        if (hatalar.isEmpty()) {
            String hata = Istek.dene(() -> {
                if (i.noVar()) musteriler.guncelle(m, hesap, sifre);
                else musteriler.ekle(m, hesap, sifre);
            });
            if (hata == null) {
                i.oturum().bildir(i.noVar() ? "Müşteri güncellendi." : "Müşteri eklendi.", null);
                i.yonlendir("/Musteriler");
                return;
            }
            hatalar.add(hata);
        }
        formGoster(i, m, mevcutHesap, i.form("hesapAdi"), hatalar);
    }

    public void sil(Istek i) throws IOException, SQLException {
        i.yapVeDon(() -> musteriler.sil(i.no(0)), "Müşteri silindi.", "/Musteriler");
    }

    private void formGoster(Istek i, Musteri m, String mevcutHesap, String hesapAdi, List<String> hatalar) throws IOException {
        String baslik = i.noVar() ? "Müşteriyi düzenle" : "Müşteri ekle";
        String hesap = mevcutHesap != null
                ? doldur("<p class=\"soluk\">Giriş hesabı: <strong>{ad}</strong></p>", "ad", mevcutHesap)
                : doldur("""
                <fieldset><legend>Giriş hesabı <span class="soluk">(isteğe bağlı)</span></legend>
                    <p class="soluk">Hesap açarsanız müşteri cihazının durumunu kendisi takip edebilir.</p>
                    <div class="iki">
                        <label>Kullanıcı adı <input name="hesapAdi" value="{ad}" autocomplete="off" maxlength="30"></label>
                        <label>Şifre <input name="sifre" type="password" autocomplete="new-password"><small>En az 8 karakter; harf ve rakam içermeli.</small></label>
                    </div>
                </fieldset>
                """, "ad", hesapAdi);
        i.sayfa(baslik, doldur("""
                <h1>{baslik}</h1>
                <form method="post" class="form">{!kod}
                    {!hatalar}
                    <div class="iki">
                        <label>Ad <input name="ad" value="{ad}" maxlength="50" required></label>
                        <label>Soyad <input name="soyad" value="{soyad}" maxlength="50" required></label>
                        <label>Telefon <input name="telefon" value="{telefon}" type="tel" placeholder="05XX XXX XX XX" required></label>
                        <label>E-posta <span class="soluk">(isteğe bağlı)</span> <input name="eposta" value="{eposta}" type="email" maxlength="100"></label>
                    </div>
                    <label>Adres <span class="soluk">(isteğe bağlı)</span> <textarea name="adres" rows="2" maxlength="250">{adres}</textarea></label>
                    {!hesap}
                    <div class="form-alt"><button class="dugme">Kaydet</button><a href="/Musteriler">Vazgeç</a></div>
                </form>
                """, "baslik", baslik, "kod", Duzen.formKodu(i), "hatalar", Html.hatalar(hatalar), "ad", m.ad(),
                "soyad", m.soyad(), "telefon", m.telefon(), "eposta", m.eposta(), "adres", m.adres(), "hesap", hesap));
    }
}
