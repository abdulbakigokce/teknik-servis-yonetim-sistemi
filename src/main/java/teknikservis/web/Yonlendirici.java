package teknikservis.web;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import java.io.IOException;
import java.io.InputStream;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import teknikservis.model.Rol;
import teknikservis.veri.HataMesaji;
import teknikservis.veri.KullaniciDeposu;

/** Gelen isteği adresine göre ilgili sayfaya götürür; giriş, rol ve form denetimini burada yapar. */
public class Yonlendirici implements HttpHandler {
    private static final Logger GUNLUK = Logger.getLogger("teknikservis");
    private static final Map<String, String> STATIK = Map.of(
            "/site.css", "text/css; charset=utf-8",
            "/site.js", "text/javascript; charset=utf-8",
            "/simge.svg", "image/svg+xml");

    /** Bir sayfanın isteğe verdiği yanıt. */
    public interface Sayfa {
        void calistir(Istek i) throws IOException, SQLException;
    }

    /** roller null ise sayfa giriş yapmadan da açılır. */
    private record Yol(String yontem, Pattern desen, Set<Rol> roller, Sayfa sayfa) { }

    private final List<Yol> yollar = new ArrayList<>();
    private final KullaniciDeposu kullanicilar;

    public Yonlendirici(KullaniciDeposu kullanicilar) {
        this.kullanicilar = kullanicilar;
    }

    /** Adreste {no} yazan yere yalnızca sayı gelebilir. */
    public Yonlendirici get(String adres, Set<Rol> roller, Sayfa sayfa) {
        return ekle("GET", adres, roller, sayfa);
    }

    public Yonlendirici post(String adres, Set<Rol> roller, Sayfa sayfa) {
        return ekle("POST", adres, roller, sayfa);
    }

    private Yonlendirici ekle(String yontem, String adres, Set<Rol> roller, Sayfa sayfa) {
        yollar.add(new Yol(yontem, Pattern.compile(adres.replace("{no}", "([0-9]{1,9})")), roller, sayfa));
        return this;
    }

    @Override
    public void handle(HttpExchange ag) throws IOException {
        try (ag) {
            Istek i;
            try {
                i = new Istek(ag);
            } catch (Istek.BozukIstek h) {
                ag.sendResponseHeaders(400, -1);
                return;
            }
            try {
                calistir(i, ag);
            } catch (SQLException h) {
                GUNLUK.log(Level.WARNING, "Veritabani hatasi: " + i.yol(), h);
                hataSayfasi(i, HataMesaji.baglantiHatasi(h));
            } catch (RuntimeException h) {
                GUNLUK.log(Level.SEVERE, "Beklenmeyen hata: " + i.yol(), h);
                hataSayfasi(i, false);
            }
        }
    }

    private void calistir(Istek i, HttpExchange ag) throws IOException, SQLException {
        String tur = STATIK.get(i.yol());
        if (tur != null) {
            try (InputStream dosya = Yonlendirici.class.getResourceAsStream("/statik" + i.yol())) {
                i.gonder(200, tur, dosya.readAllBytes());
            }
            return;
        }

        // Hesap pasife alınır, silinir ya da rolü değişirse açık oturum da sona erer
        if (i.kullanici() != null && !kullanicilar.gecerliMi(i.kullanici())) i.oturumKapat();

        String yontem = i.post() ? "POST" : "GET";
        for (Yol y : yollar) {
            Matcher m = y.desen().matcher(i.yol());
            if (!y.yontem().equals(yontem) || !m.matches()) continue;

            if (y.roller() != null) {
                if (i.kullanici() == null) {
                    String donus = i.post() ? "" : "?donus=" + URLEncoder.encode(ag.getRequestURI().toString(), StandardCharsets.UTF_8);
                    i.yonlendir("/Giris" + donus);
                    return;
                }
                if (!y.roller().contains(i.kullanici().rol())) {
                    i.yetkisiz();
                    return;
                }
            }
            if (i.post() && !i.formKoduDogru()) {
                i.sayfa(400, "Form süresi doldu", """
                        <section><h1>Formun süresi dolmuş</h1>
                        <p>Sayfayı yeniden açıp işlemi tekrar deneyin.</p>
                        <a class="dugme" href="/">Ana sayfaya dön</a></section>
                        """);
                return;
            }
            int[] no = new int[m.groupCount()];
            for (int g = 0; g < no.length; g++) no[g] = Integer.parseInt(m.group(g + 1));
            i.yolNo(no);
            y.sayfa().calistir(i);
            return;
        }
        if (i.kullanici() == null) i.yonlendir("/Giris");
        else i.bulunamadi();
    }

    private static void hataSayfasi(Istek i, boolean veritabaniKapali) throws IOException {
        i.html(500, Html.doldur("""
                <!DOCTYPE html>
                <html lang="tr"><head><meta charset="utf-8"><title>Hata · Teknik Servis</title><link rel="stylesheet" href="/site.css"></head>
                <body><main class="tek"><section class="giris">
                <h1>{baslik}</h1><p>{aciklama}</p><a class="dugme" href="/">Ana sayfaya dön</a>
                </section></main></body></html>
                """, "baslik", veritabaniKapali ? "Veritabanına bağlanılamadı" : "İşlem tamamlanamadı",
                "aciklama", veritabaniKapali
                        ? "PostgreSQL'in çalıştığını ve ayarlar.properties içindeki bağlantı bilgisini kontrol edip sayfayı yenileyin."
                        : "Beklenmeyen bir hata oluştu. Ana sayfaya dönüp yeniden deneyin."));
    }
}
