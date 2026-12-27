package teknikservis.sayfa;

import static teknikservis.web.Html.doldur;

import java.io.IOException;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import teknikservis.model.Personel;
import teknikservis.model.Rol;
import teknikservis.model.Secenek;
import teknikservis.veri.PersonelDeposu;
import teknikservis.web.Duzen;
import teknikservis.web.Html;
import teknikservis.web.Istek;

/** Personel ve giriş hesaplarının yönetimi (yalnızca yönetici). */
public class PersonelSayfasi {
    private static final List<Secenek> ROLLER = List.of(new Secenek(3, Rol.TEKNISYEN.ad),
            new Secenek(2, Rol.PERSONEL.ad), new Secenek(1, Rol.YONETICI.ad));

    private final PersonelDeposu personel;

    public PersonelSayfasi(PersonelDeposu personel) {
        this.personel = personel;
    }

    public void listele(Istek i) throws IOException, SQLException {
        String q = i.sorgu("q");
        List<Personel> liste = personel.listele(q);
        StringBuilder satirlar = new StringBuilder();
        for (Personel p : liste)
            satirlar.append(doldur("""
                    <tr>
                        <td>{ad}</td><td>{hesap}</td><td>{rol}</td><td class="tarih">{telefon}</td><td class="sag">{is}</td><td>{durum}</td>
                        <td class="islem"><a href="/Personel/Form/{id}">Düzenle</a> {!sil}</td>
                    </tr>
                    """, "id", p.id(), "ad", p.adSoyad(), "hesap", p.kullaniciAdi(), "rol", p.rol().ad, "telefon", p.telefon(),
                    "is", p.acikIs(), "durum", p.aktif() ? "Aktif" : "Pasif",
                    "sil", p.kullaniciId() == i.kullanici().id() ? ""
                            : Duzen.silFormu(i, "/Personel/Sil/" + p.id(), p.adSoyad() + " ve giriş hesabı silinsin mi?")));
        String tablo = liste.isEmpty() ? "<p class=\"bos\">Eşleşen personel yok.</p>" : doldur("""
                <div class="tablo-kap"><table>
                <thead><tr><th>Ad soyad</th><th>Kullanıcı adı</th><th>Rol</th><th>Telefon</th><th class="sag">Açık iş</th><th>Hesap</th><th></th></tr></thead>
                <tbody>{!satirlar}</tbody></table></div>
                """, "satirlar", satirlar);
        i.sayfa("Personel", doldur("""
                <header class="ust"><h1>Personel ve kullanıcı hesapları</h1><a class="dugme" href="/Personel/Form">Personel ekle</a></header>
                <form class="suzgec" role="search">
                    <input type="search" name="q" value="{q}" placeholder="Ad, telefon, kullanıcı adı veya rol" aria-label="Personel ara">
                    <button class="dugme ikincil">Ara</button>
                </form>
                {!tablo}
                """, "q", q, "tablo", tablo));
    }

    public void form(Istek i) throws IOException, SQLException {
        if (!i.noVar()) {
            formGoster(i, new Personel(0, "", "", "", 0, "", Rol.TEKNISYEN, true, 0), List.of());
            return;
        }
        Optional<Personel> p = personel.getir(i.no(0));
        if (p.isEmpty()) i.bulunamadi();
        else formGoster(i, p.get(), List.of());
    }

    public void kaydet(Istek i) throws IOException, SQLException {
        Personel eski = i.noVar() ? personel.getir(i.no(0)).orElse(null) : null;
        if (i.noVar() && eski == null) {
            i.bulunamadi();
            return;
        }
        List<String> hatalar = new ArrayList<>();
        String sifre = i.formHam("sifre");

        // Kullanıcı adı ve rol yalnızca eklerken belirlenir
        Rol rol;
        String hesapAdi;
        if (eski == null) {
            Integer rolId = Istek.sayi(i.form("rolId"));
            boolean gecerli = ROLLER.stream().anyMatch(r -> Integer.valueOf(r.id()).equals(rolId));
            if (!gecerli) hatalar.add("Rol seçin.");
            rol = gecerli ? Rol.bul(rolId) : Rol.TEKNISYEN;
            hesapAdi = i.form("kullaniciAdi");
            Denetim.hesapAdi(hatalar, hesapAdi);
        } else {
            rol = eski.rol();
            hesapAdi = eski.kullaniciAdi();
        }
        Personel p = new Personel(eski == null ? 0 : eski.id(), i.form("ad"), i.form("soyad"),
                Denetim.telefonSadelestir(i.form("telefon")), eski == null ? 0 : eski.kullaniciId(), hesapAdi, rol,
                eski == null || !i.form("aktif").isEmpty(), 0);
        Denetim.zorunlu(hatalar, p.ad(), "Ad", 50);
        Denetim.zorunlu(hatalar, p.soyad(), "Soyad", 50);
        Denetim.telefon(hatalar, p.telefon());
        if (eski == null || !sifre.isEmpty()) Denetim.sifre(hatalar, sifre);
        if (!p.aktif() && p.kullaniciId() == i.kullanici().id()) hatalar.add("Kendi hesabınızı pasife alamazsınız.");

        if (hatalar.isEmpty()) {
            String hata = Istek.dene(() -> {
                if (eski == null) personel.ekle(p, sifre);
                else personel.guncelle(p, sifre.isEmpty() ? null : sifre);
            });
            if (hata == null) {
                i.oturum().bildir(eski == null ? "Personel eklendi." : "Personel güncellendi.", null);
                i.yonlendir("/Personel");
                return;
            }
            hatalar.add(hata);
        }
        formGoster(i, p, hatalar);
    }

    public void sil(Istek i) throws IOException, SQLException {
        Optional<Personel> p = personel.getir(i.no(0));
        if (p.isEmpty()) {
            i.bulunamadi();
        } else if (p.get().kullaniciId() == i.kullanici().id()) {
            i.oturum().bildir(null, "Kendi hesabınızı silemezsiniz.");
            i.yonlendir("/Personel");
        } else {
            i.yapVeDon(() -> personel.sil(p.get()), "Personel silindi.", "/Personel");
        }
    }

    private void formGoster(Istek i, Personel p, List<String> hatalar) throws IOException {
        boolean yeni = !i.noVar();
        String baslik = yeni ? "Personel ekle" : "Personeli düzenle";
        String hesap = yeni ? doldur("""
                <label>Rol <select name="rolId">{!roller}</select><small>Rol sonradan değiştirilemez.</small></label>
                <label>Kullanıcı adı <input name="kullaniciAdi" value="{ad}" autocomplete="off" maxlength="30" required></label>
                <label>Şifre <input name="sifre" type="password" autocomplete="new-password" required><small>En az 8 karakter; harf ve rakam içermeli.</small></label>
                """, "roller", Html.secenekler(ROLLER, p.rol().id), "ad", p.kullaniciAdi())
                : """
                <label>Yeni şifre <input name="sifre" type="password" autocomplete="new-password"><small>Değiştirmek istemiyorsanız boş bırakın.</small></label>
                """;
        String aktif = yeni ? "" : doldur("""
                <label class="kutu"><input type="checkbox" name="aktif" value="1"{!secili}> Hesap aktif <small>Pasif hesapla giriş yapılamaz.</small></label>
                """, "secili", p.aktif() ? " checked" : "");
        i.sayfa(baslik, doldur("""
                <h1>{baslik}</h1>
                <form method="post" class="form">{!kod}
                    {!hatalar}
                    <div class="iki">
                        <label>Ad <input name="ad" value="{ad}" maxlength="50" required></label>
                        <label>Soyad <input name="soyad" value="{soyad}" maxlength="50" required></label>
                        <label>Telefon <input name="telefon" value="{telefon}" type="tel" placeholder="05XX XXX XX XX" required></label>
                        {!hesap}
                    </div>
                    {!aktif}
                    <div class="form-alt"><button class="dugme">Kaydet</button><a href="/Personel">Vazgeç</a></div>
                </form>
                """, "baslik", baslik, "kod", Duzen.formKodu(i), "hatalar", Html.hatalar(hatalar), "ad", p.ad(),
                "soyad", p.soyad(), "telefon", p.telefon(), "hesap", hesap, "aktif", aktif));
    }
}
