package teknikservis.sayfa;

import static teknikservis.web.Html.doldur;

import java.io.IOException;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import teknikservis.model.Kullanici;
import teknikservis.veri.KullaniciDeposu;
import teknikservis.web.Duzen;
import teknikservis.web.Html;
import teknikservis.web.Istek;

/** Giriş, çıkış ve şifre değiştirme. */
public class GirisSayfasi {
    private final KullaniciDeposu kullanicilar;

    public GirisSayfasi(KullaniciDeposu kullanicilar) {
        this.kullanicilar = kullanicilar;
    }

    public void goster(Istek i) throws IOException {
        if (i.kullanici() != null) i.yonlendir("/");
        else form(i, "", List.of());
    }

    public void giris(Istek i) throws IOException, SQLException {
        Optional<Kullanici> k = kullanicilar.giris(i.form("kullaniciAdi"), i.formHam("sifre"));
        if (k.isEmpty()) {
            form(i, i.form("kullaniciAdi"), List.of("Kullanıcı adı veya şifre hatalı."));
            return;
        }
        i.oturumAc(k.get());
        // Yalnızca bu sitenin içindeki bir adrese dönülür
        String donus = i.sorgu("donus");
        i.yonlendir(donus.matches("/(?!/)[!-\\[\\]-~]*") ? donus : "/");
    }

    public void cikis(Istek i) throws IOException {
        i.oturumKapat();
        i.yonlendir("/Giris");
    }

    private void form(Istek i, String ad, List<String> hatalar) throws IOException {
        i.sayfa("Giriş", doldur("""
                <section class="giris">
                    <img src="/simge.svg" alt="" width="48" height="48">
                    <h1>Teknik Servis Yönetim Sistemi</h1>
                    <p class="soluk">Devam etmek için hesabınızla giriş yapın.</p>
                    <form method="post">{!kod}
                        {!hatalar}
                        <label>Kullanıcı adı <input name="kullaniciAdi" value="{ad}" autocomplete="username" autocapitalize="none" required autofocus></label>
                        <label>Şifre <input type="password" name="sifre" autocomplete="current-password" required></label>
                        <button class="dugme">Giriş yap</button>
                    </form>
                </section>
                """, "kod", Duzen.formKodu(i), "hatalar", Html.hatalar(hatalar), "ad", ad));
    }

    // ---- Şifre değiştirme ----

    public void hesabim(Istek i) throws IOException {
        sifreFormu(i, List.of());
    }

    public void sifreDegistir(Istek i) throws IOException, SQLException {
        List<String> hatalar = new ArrayList<>();
        String yeni = i.formHam("yeni");
        Denetim.sifre(hatalar, yeni);
        if (hatalar.isEmpty() && !yeni.equals(i.formHam("tekrar"))) hatalar.add("Yeni şifreler birbiriyle aynı değil.");
        if (hatalar.isEmpty() && !kullanicilar.sifreDegistir(i.kullanici().id(), i.formHam("eski"), yeni))
            hatalar.add("Mevcut şifre hatalı.");
        if (!hatalar.isEmpty()) {
            sifreFormu(i, hatalar);
            return;
        }
        i.oturum().bildir("Şifreniz değiştirildi.", null);
        i.yonlendir("/");
    }

    private void sifreFormu(Istek i, List<String> hatalar) throws IOException {
        i.sayfa("Şifre değiştir", doldur("""
                <h1>Şifre değiştir</h1>
                <form method="post" class="form dar">{!kod}
                    {!hatalar}
                    <label>Mevcut şifre <input type="password" name="eski" autocomplete="current-password" required></label>
                    <label>Yeni şifre <input type="password" name="yeni" autocomplete="new-password" minlength="8" required><small>En az 8 karakter; harf ve rakam içermeli.</small></label>
                    <label>Yeni şifre (tekrar) <input type="password" name="tekrar" autocomplete="new-password" required></label>
                    <div class="form-alt"><button class="dugme">Şifreyi değiştir</button></div>
                </form>
                """, "kod", Duzen.formKodu(i), "hatalar", Html.hatalar(hatalar)));
    }
}
