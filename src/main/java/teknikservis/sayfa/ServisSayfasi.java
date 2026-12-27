package teknikservis.sayfa;

import static teknikservis.web.Html.doldur;

import java.io.IOException;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import teknikservis.model.Cihaz;
import teknikservis.model.DurumGecmisi;
import teknikservis.model.Kullanici;
import teknikservis.model.Rol;
import teknikservis.model.Secenek;
import teknikservis.model.ServisIslemi;
import teknikservis.model.ServisOzet;
import teknikservis.veri.CihazDeposu;
import teknikservis.veri.PersonelDeposu;
import teknikservis.veri.ServisDeposu;
import teknikservis.web.Duzen;
import teknikservis.web.Html;
import teknikservis.web.Istek;

/** Servis kaydı açma, listeleme, ayrıntı, durum değiştirme, işlem ekleme, güncelleme ve silme. */
public class ServisSayfasi {
    private final ServisDeposu servisler;
    private final CihazDeposu cihazlar;
    private final PersonelDeposu personel;

    public ServisSayfasi(ServisDeposu servisler, CihazDeposu cihazlar, PersonelDeposu personel) {
        this.servisler = servisler;
        this.cihazlar = cihazlar;
        this.personel = personel;
    }

    // ---- Liste ----

    public void listele(Istek i) throws IOException, SQLException {
        Kullanici k = i.kullanici();
        String q = i.sorgu("q");
        Integer durum = Istek.sayi(i.sorgu("durum"));
        List<ServisOzet> liste = servisler.listele(k, q, durum, false);
        String baslik = switch (k.rol()) {
            case TEKNISYEN -> "İşlerim";
            case MUSTERI -> "Servis kayıtlarım";
            default -> "Servis kayıtları";
        };
        i.sayfa(baslik, doldur("""
                <header class="ust"><h1>{baslik}</h1>{!ac}</header>
                <form class="suzgec" role="search">
                    <input type="search" name="q" value="{q}" placeholder="Müşteri, cihaz, seri no, arıza" aria-label="Servis kaydı ara">
                    <select name="durum" aria-label="Durum"><option value="">Bütün durumlar</option>{!durumlar}</select>
                    <button class="dugme ikincil">Ara</button>
                </form>
                {!tablo}
                """, "baslik", baslik, "q", q, "durumlar", Html.secenekler(servisler.durumlar(), durum),
                "ac", k.kayitYonetir() ? "<a class=\"dugme\" href=\"/Servisler/Ac\">Servis kaydı aç</a>" : "",
                "tablo", liste.isEmpty() ? "<p class=\"bos\">Eşleşen servis kaydı yok.</p>" : Duzen.servisTablosu(k, liste)));
    }

    // ---- Kayıt açma ----

    public void acFormu(Istek i) throws IOException, SQLException {
        acGoster(i, null, "", null, List.of());
    }

    public void ac(Istek i) throws IOException, SQLException {
        Integer cihaz = Istek.sayi(i.form("cihazId"));
        Integer teknisyen = Istek.sayi(i.form("teknisyenId"));
        String ariza = i.form("ariza");
        List<String> hatalar = new ArrayList<>();
        if (cihaz == null) hatalar.add("Cihaz seçin.");
        Denetim.zorunlu(hatalar, ariza, "Arıza açıklaması", 500);
        if (hatalar.isEmpty()) {
            int[] no = new int[1];
            String hata = Istek.dene(() -> no[0] = servisler.ac(cihaz, ariza, teknisyen, i.kullanici().id()));
            if (hata == null) {
                i.oturum().bildir("Servis kaydı açıldı.", null);
                i.yonlendir("/Servisler/Detay/" + no[0]);
                return;
            }
            hatalar.add(hata);
        }
        acGoster(i, cihaz, ariza, teknisyen, hatalar);
    }

    private void acGoster(Istek i, Integer cihaz, String ariza, Integer teknisyen, List<String> hatalar) throws IOException, SQLException {
        List<Secenek> uygun = new ArrayList<>();
        for (Cihaz c : cihazlar.serviseUygun())
            uygun.add(new Secenek(c.id(), c.musteri() + ": " + c.cihazAdi() + " (" + c.seriNo() + ")"));
        String form = uygun.isEmpty()
                ? "<p class=\"bos\">Kayıt açılabilecek cihaz yok. Önce <a href=\"/Cihazlar/Form\">cihaz ekleyin</a>.</p>"
                : doldur("""
                <form method="post" class="form">{!kod}
                    {!hatalar}
                    <label>Cihaz <select name="cihazId" required><option value="">Seçin</option>{!cihazlar}</select>
                        <small>Hâlâ serviste olan cihazlar listelenmez. Cihaz yeni geldiyse önce <a href="/Cihazlar/Form">cihaz ekleyin</a>.</small></label>
                    <label>Arıza açıklaması <textarea name="ariza" rows="3" maxlength="500" required>{ariza}</textarea></label>
                    <label>Teknisyen <select name="teknisyenId"><option value="">Sonra atanacak</option>{!teknisyenler}</select></label>
                    <div class="form-alt"><button class="dugme">Servis kaydı aç</button><a href="/Servisler">Vazgeç</a></div>
                </form>
                """, "kod", Duzen.formKodu(i), "hatalar", Html.hatalar(hatalar), "cihazlar", Html.secenekler(uygun, cihaz),
                "ariza", ariza, "teknisyenler", Html.secenekler(personel.teknisyenler(), teknisyen));
        i.sayfa("Servis kaydı aç", "<h1>Servis kaydı aç</h1>" + form);
    }

    // ---- Düzenleme ----

    public void duzenleFormu(Istek i) throws IOException, SQLException {
        ServisOzet s = duzenlenecek(i);
        if (s != null) duzenleGoster(i, s, s.ariza(), s.teknisyenId(), List.of());
    }

    public void duzenle(Istek i) throws IOException, SQLException {
        ServisOzet s = duzenlenecek(i);
        if (s == null) return;
        String ariza = i.form("ariza");
        Integer teknisyen = Istek.sayi(i.form("teknisyenId"));
        List<String> hatalar = new ArrayList<>();
        Denetim.zorunlu(hatalar, ariza, "Arıza açıklaması", 500);
        if (hatalar.isEmpty()) {
            String hata = Istek.dene(() -> servisler.guncelle(s.id(), ariza, teknisyen));
            if (hata == null) {
                i.oturum().bildir("Servis kaydı güncellendi.", null);
                i.yonlendir("/Servisler/Detay/" + s.id());
                return;
            }
            hatalar.add(hata);
        }
        duzenleGoster(i, s, ariza, teknisyen, hatalar);
    }

    /** Düzenlenebilecek kaydı bulur; yoksa yanıtı kendisi verir ve null döndürür. */
    private ServisOzet duzenlenecek(Istek i) throws IOException, SQLException {
        Optional<ServisOzet> s = servisler.getir(i.no(0));
        if (s.isEmpty()) {
            i.bulunamadi();
            return null;
        }
        if (s.get().teslimEdildi()) {
            i.oturum().bildir(null, "Teslim edilmiş kayıt düzenlenemez.");
            i.yonlendir("/Servisler/Detay/" + s.get().id());
            return null;
        }
        return s.get();
    }

    private void duzenleGoster(Istek i, ServisOzet s, String ariza, Integer teknisyen, List<String> hatalar) throws IOException, SQLException {
        List<Secenek> teknisyenler = new ArrayList<>(personel.teknisyenler());
        // Kayıttaki teknisyenin hesabı pasife alınmışsa listede yine de görünsün
        if (s.teknisyenId() != null && teknisyenler.stream().noneMatch(t -> t.id() == s.teknisyenId()))
            teknisyenler.add(new Secenek(s.teknisyenId(), s.teknisyen() + " (pasif)"));
        i.sayfa("Kayıt #" + s.id() + " düzenle", doldur("""
                <h1>Kayıt #{id}</h1>
                <p class="soluk">{musteri}, {cihaz}</p>
                <form method="post" class="form">{!kod}
                    {!hatalar}
                    <label>Arıza açıklaması <textarea name="ariza" rows="3" maxlength="500" required>{ariza}</textarea></label>
                    <label>Teknisyen <select name="teknisyenId"><option value="">Atanmadı</option>{!teknisyenler}</select></label>
                    <div class="form-alt"><button class="dugme">Kaydet</button><a href="/Servisler/Detay/{id}">Vazgeç</a></div>
                </form>
                """, "id", s.id(), "musteri", s.musteri(), "cihaz", s.cihazAdi(), "kod", Duzen.formKodu(i),
                "hatalar", Html.hatalar(hatalar), "ariza", ariza, "teknisyenler", Html.secenekler(teknisyenler, teknisyen)));
    }

    // ---- Ayrıntı ----

    public void detay(Istek i) throws IOException, SQLException {
        Kullanici k = i.kullanici();
        ServisOzet s = servisler.getir(i.no(0)).orElse(null);
        // Yetkisiz kayıt da "bulunamadı" sayılır; böylece başka bir kaydın varlığı belli olmaz
        if (s == null || !k.gorebilir(s)) {
            i.bulunamadi();
            return;
        }
        boolean duzenlenebilir = !s.teslimEdildi() && k.degistirebilir(s);
        i.sayfa("Servis kaydı #" + s.id(), doldur("""
                <header class="ust"><h1>Servis kaydı #{id}</h1>{!ustIslem}</header>
                {!cizgi}
                {!durumFormu}
                <div class="detay">
                    <section>
                        <h2>Bilgiler</h2>
                        <dl>
                            <dt>Müşteri</dt><dd>{musteri}, {telefon}</dd>
                            <dt>Cihaz</dt><dd>{cihaz} ({tur})</dd>
                            <dt>Seri no</dt><dd>{seri}</dd>
                            <dt>Arıza</dt><dd>{ariza}</dd>
                            <dt>Teknisyen</dt><dd>{teknisyen}</dd>
                            <dt>Teslim alma</dt><dd>{alma}</dd>
                            {!teslim}
                        </dl>
                    </section>
                    <section><h2>Durum geçmişi</h2><ol class="gecmis">{!gecmis}</ol></section>
                </div>
                <section><h2>Yapılan işlemler</h2>{!islemler}</section>
                """, "id", s.id(), "ustIslem", k.kayitYonetir() ? ustIslem(i, s) : "", "cizgi", Duzen.durumCizgisi(s.durumId()),
                "durumFormu", duzenlenebilir ? durumFormu(i, k, s) : "", "musteri", s.musteri(), "telefon", s.musteriTelefon(),
                "cihaz", s.cihazAdi(), "tur", s.tur(), "seri", s.seriNo(), "ariza", s.ariza(),
                "teknisyen", s.teknisyen() == null ? "Atanmadı" : s.teknisyen(), "alma", Html.an(s.teslimAlma()),
                "teslim", s.teslimTarihi() == null ? "" : "<dt>Teslim</dt><dd>" + Html.an(s.teslimTarihi()) + "</dd>",
                "gecmis", gecmis(k, servisler.gecmis(s.id())), "islemler", islemler(i, s, duzenlenebilir)));
    }

    private String ustIslem(Istek i, ServisOzet s) {
        return doldur("""
                <div class="ust-islem">{!duzenle}
                <form method="post" action="/Servisler/Sil/{id}" data-onay="Kayıt #{id}, işlemleri ve durum geçmişiyle birlikte kalıcı olarak silinsin mi?">{!kod}<button class="dugme tehlike">Sil</button></form>
                </div>
                """, "id", s.id(), "kod", Duzen.formKodu(i), "duzenle", s.teslimEdildi() ? ""
                : "<a class=\"dugme ikincil\" href=\"/Servisler/Duzenle/" + s.id() + "\">Düzenle</a>");
    }

    private String durumFormu(Istek i, Kullanici k, ServisOzet s) throws SQLException {
        String ileri = "", geri = "";
        for (Secenek d : servisler.durumlar()) {
            if (d.id() == s.durumId() + 1 && s.teknisyenId() != null && durumYetkisi(k, d.id()))
                ileri = doldur("<button class=\"dugme\" name=\"yeni\" value=\"{id}\">“{ad}” durumuna geçir</button>", "id", d.id(), "ad", d.ad());
            if (d.id() == s.durumId() - 1)
                geri = doldur("<button class=\"dugme ikincil\" name=\"yeni\" value=\"{id}\">“{ad}” durumuna geri al</button>", "id", d.id(), "ad", d.ad());
        }
        return doldur("""
                <form method="post" action="/Servisler/Durum/{id}" class="durum-form">{!kod}{!ileri}{!geri}{!uyari}</form>
                """, "id", s.id(), "kod", Duzen.formKodu(i), "ileri", ileri, "geri", geri, "uyari", s.teknisyenId() != null ? ""
                : "<span class=\"soluk\">İncelemeye başlamak için önce teknisyen atayın.</span>");
    }

    private String gecmis(Kullanici k, List<DurumGecmisi> liste) {
        StringBuilder s = new StringBuilder();
        for (DurumGecmisi g : liste)
            s.append(doldur("<li><time>{zaman}</time> <span>{metin}</span>{!kim}</li>", "zaman", Html.an(g.zaman()),
                    "metin", g.eski() == null ? "Kayıt açıldı: " + g.yeni() : g.eski() + " → " + g.yeni(),
                    "kim", k.rol() == Rol.MUSTERI || g.kullanici() == null ? "" : " <small>" + Html.kacis(g.kullanici()) + "</small>"));
        return s.toString();
    }

    private String islemler(Istek i, ServisOzet s, boolean duzenlenebilir) throws SQLException {
        List<ServisIslemi> liste = servisler.islemler(s.id());
        StringBuilder satirlar = new StringBuilder();
        for (ServisIslemi x : liste)
            satirlar.append(doldur("""
                    <tr><td>{no}</td><td class="uzun">{aciklama}</td><td class="tarih">{tarih}</td><td class="sag">{ucret}</td>{!sil}</tr>
                    """, "no", x.no(), "aciklama", x.aciklama(), "tarih", Html.gun(x.tarih()), "ucret", Html.para(x.ucret()),
                    "sil", duzenlenebilir ? "<td class=\"islem\">" + Duzen.silFormu(i, "/Servisler/IslemSil/" + s.id() + "/" + x.no(),
                            "“" + x.aciklama() + "” işlemi silinsin mi?") + "</td>" : ""));
        String tablo = liste.isEmpty() ? "<p class=\"bos\">Henüz işlem girilmedi.</p>" : doldur("""
                <div class="tablo-kap"><table>
                <thead><tr><th>No</th><th>İşlem</th><th>Tarih</th><th class="sag">Ücret</th>{!bosBaslik}</tr></thead>
                <tbody>{!satirlar}</tbody>
                <tfoot><tr><td colspan="3">Toplam</td><td class="sag">{toplam}</td>{!bos}</tr></tfoot>
                </table></div>
                """, "satirlar", satirlar, "toplam", Html.para(s.toplamUcret()),
                "bosBaslik", duzenlenebilir ? "<th></th>" : "", "bos", duzenlenebilir ? "<td></td>" : "");
        if (!duzenlenebilir) return tablo;
        return tablo + doldur("""
                <form method="post" action="/Servisler/Islem/{id}" class="satir-form">{!kod}
                    <label>İşlem <input name="aciklama" maxlength="250" required></label>
                    <label>Ücret (₺) <input name="ucret" type="number" min="0" max="99999999" step="0.01" required></label>
                    <button class="dugme ikincil">İşlem ekle</button>
                </form>
                """, "id", s.id(), "kod", Duzen.formKodu(i));
    }

    // ---- Ayrıntı sayfasındaki işlemler ----

    /** Cihazı müşteriye yalnızca servis personeli veya yönetici teslim eder. */
    private static boolean durumYetkisi(Kullanici k, int yeniDurum) {
        return yeniDurum != ServisOzet.TESLIM_EDILDI || k.kayitYonetir();
    }

    public void durumDegistir(Istek i) throws IOException, SQLException {
        Integer yeni = Istek.sayi(i.form("yeni"));
        if (yeni != null && !durumYetkisi(i.kullanici(), yeni)) {
            i.yetkisiz();
            return;
        }
        degistir(i, () -> servisler.durumDegistir(i.no(0), yeni == null ? 0 : yeni, i.kullanici().id()), "Durum güncellendi.");
    }

    public void islemEkle(Istek i) throws IOException, SQLException {
        String aciklama = i.form("aciklama");
        String ucret = i.form("ucret").replace(',', '.');
        if (aciklama.isEmpty() || aciklama.length() > 250 || !ucret.matches("[0-9]{1,8}(\\.[0-9]{1,2})?")) {
            i.oturum().bildir(null, "İşlem açıklaması ve sıfırdan küçük olmayan bir ücret girin.");
            i.yonlendir("/Servisler/Detay/" + i.no(0));
            return;
        }
        degistir(i, () -> servisler.islemEkle(i.no(0), aciklama, new BigDecimal(ucret)), "İşlem eklendi.");
    }

    public void islemSil(Istek i) throws IOException, SQLException {
        degistir(i, () -> servisler.islemSil(i.no(0), i.no(1)), "İşlem silindi.");
    }

    public void sil(Istek i) throws IOException, SQLException {
        i.yapVeDon(() -> servisler.sil(i.no(0)), "Servis kaydı silindi.", "/Servisler");
    }

    /** Kullanıcının bu kaydı değiştirme yetkisi varsa işi yapar. */
    private void degistir(Istek i, Istek.Is is, String mesaj) throws IOException, SQLException {
        Optional<ServisOzet> s = servisler.getir(i.no(0));
        if (s.isEmpty() || !i.kullanici().degistirebilir(s.get())) i.bulunamadi();
        else i.yapVeDon(is, mesaj, "/Servisler/Detay/" + i.no(0));
    }
}
