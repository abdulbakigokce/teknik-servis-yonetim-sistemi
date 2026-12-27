package teknikservis.web;

import com.sun.net.httpserver.HttpExchange;
import java.io.IOException;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.Map;
import teknikservis.model.Kullanici;
import teknikservis.veri.HataMesaji;

/** Tek bir HTTP isteği ve yanıtı. */
public class Istek {
    private static final int EN_BUYUK_FORM = 64 * 1024;
    private static final String CEREZ = "TSOTURUM";

    private final HttpExchange ag;
    private final Map<String, String> sorgu;
    private final Map<String, String> form;
    private int[] yolNo = new int[0];
    private Oturum oturum;

    /** Çözülemeyen veya fazla büyük istek. */
    public static class BozukIstek extends Exception {
        BozukIstek(String neden) {
            super(neden);
        }
    }

    /** Veritabanında yapılacak iş. */
    public interface Is {
        void yap() throws SQLException;
    }

    public Istek(HttpExchange ag) throws IOException, BozukIstek {
        this.ag = ag;
        sorgu = coz(ag.getRequestURI().getRawQuery());
        byte[] govde = ag.getRequestBody().readNBytes(EN_BUYUK_FORM + 1);
        if (govde.length > EN_BUYUK_FORM) throw new BozukIstek("Form çok büyük");
        form = post() ? coz(new String(govde, StandardCharsets.UTF_8)) : Map.of();
        oturum = Oturum.bul(cerez());
    }

    // ---- İstek ----

    public boolean post() {
        return ag.getRequestMethod().equals("POST");
    }

    public String yol() {
        return ag.getRequestURI().getPath();
    }

    /** Adres satırındaki değer; yoksa boş metin. */
    public String sorgu(String ad) {
        return sorgu.getOrDefault(ad, "").strip();
    }

    /** Formdaki değer; yoksa boş metin. */
    public String form(String ad) {
        return form.getOrDefault(ad, "").strip();
    }

    /** Boşluklarına dokunulmayan form değeri (şifreler için). */
    public String formHam(String ad) {
        return form.getOrDefault(ad, "");
    }

    /** Formdaki değer; boşsa null. */
    public String formYaDaBos(String ad) {
        String d = form(ad);
        return d.isEmpty() ? null : d;
    }

    /** Pozitif tam sayı; boş veya geçersizse null. */
    public static Integer sayi(String metin) {
        return metin.matches("[0-9]{1,9}") ? Integer.valueOf(metin) : null;
    }

    /** Yoldaki {no} değerleri, örneğin /Servisler/Detay/6 için no(0) = 6. */
    public int no(int sira) {
        return yolNo[sira];
    }

    /** Yolda numara varsa düzenleme, yoksa ekleme sayfasıdır. */
    public boolean noVar() {
        return yolNo.length > 0;
    }

    void yolNo(int[] numaralar) {
        yolNo = numaralar;
    }

    // ---- Oturum ----

    public Kullanici kullanici() {
        return oturum == null ? null : oturum.kullanici;
    }

    /** Oturum yoksa (giriş sayfası) kullanıcısız bir oturum açar. */
    public Oturum oturum() {
        if (oturum == null) oturumAc(null);
        return oturum;
    }

    /** Yeni bir oturum açar; varsa eskisini kapatır. */
    public void oturumAc(Kullanici k) {
        oturumKapat();
        oturum = Oturum.ac(k);
        cerezYaz(oturum.anahtar, "");
    }

    public void oturumKapat() {
        if (oturum != null) oturum.kapat();
        oturum = null;
        cerezYaz("", "; Max-Age=0");
    }

    boolean formKoduDogru() {
        return oturum != null && oturum.formKodu.equals(form("formKodu"));
    }

    private void cerezYaz(String deger, String ek) {
        ag.getResponseHeaders().set("Set-Cookie", CEREZ + "=" + deger + "; Path=/; HttpOnly; SameSite=Lax" + ek);
    }

    private String cerez() {
        for (String satir : ag.getRequestHeaders().getOrDefault("Cookie", java.util.List.of()))
            for (String c : satir.split(";"))
                if (c.strip().startsWith(CEREZ + "=")) return c.strip().substring(CEREZ.length() + 1);
        return null;
    }

    // ---- Yanıt ----

    /** Sayfayı ortak düzenin (menü, bildirim) içinde gönderir. */
    public void sayfa(String baslik, String icerik) throws IOException {
        sayfa(200, baslik, icerik);
    }

    public void sayfa(int kod, String baslik, String icerik) throws IOException {
        html(kod, Duzen.sayfa(this, baslik, icerik));
    }

    public void html(int kod, String html) throws IOException {
        ag.getResponseHeaders().set("Cache-Control", "no-store");
        gonder(kod, "text/html; charset=utf-8", html.getBytes(StandardCharsets.UTF_8));
    }

    void gonder(int kod, String tur, byte[] govde) throws IOException {
        ag.getResponseHeaders().set("Content-Type", tur);
        ag.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
        ag.getResponseHeaders().set("X-Frame-Options", "DENY");
        boolean head = ag.getRequestMethod().equals("HEAD");
        ag.sendResponseHeaders(kod, head ? -1 : govde.length);
        if (!head) ag.getResponseBody().write(govde);
    }

    public void yonlendir(String adres) throws IOException {
        ag.getResponseHeaders().set("Location", adres);
        ag.sendResponseHeaders(303, -1);
    }

    public void bulunamadi() throws IOException {
        sayfa(404, "Sayfa bulunamadı", """
                <section>
                <h1>Aradığınız sayfa veya kayıt bulunamadı</h1>
                <p>Kayıt silinmiş olabilir ya da hesabınızın bu kaydı görme yetkisi yoktur.</p>
                <a class="dugme" href="/">Ana sayfaya dön</a>
                </section>
                """);
    }

    public void yetkisiz() throws IOException {
        sayfa(403, "Yetkiniz yok", """
                <h1>Bu sayfayı açma yetkiniz yok</h1>
                <p>Hesabınızın rolü bu işleme izin vermiyor. Gerekliyse yöneticinizden yetki isteyin.</p>
                <a class="dugme" href="/">Ana sayfaya dön</a>
                """);
    }

    // ---- Veritabanı işleri ----

    /** İşi yapar; veritabanı bir kural nedeniyle reddederse mesajını döndürür, sorun yoksa null. */
    public static String dene(Is is) throws SQLException {
        try {
            is.yap();
            return null;
        } catch (SQLException h) {
            return HataMesaji.cevir(h);
        }
    }

    /** İşi yapar, sonucu bildirim olarak hazırlar ve verilen sayfaya yönlendirir. */
    public void yapVeDon(Is is, String basariMesaji, String adres) throws SQLException, IOException {
        String hata = dene(is);
        oturum().bildir(hata == null ? basariMesaji : null, hata);
        yonlendir(adres);
    }

    private static Map<String, String> coz(String metin) throws BozukIstek {
        Map<String, String> m = new HashMap<>();
        if (metin == null || metin.isEmpty()) return m;
        try {
            for (String parca : metin.split("&")) {
                int i = parca.indexOf('=');
                if (i < 0) continue;
                String deger = URLDecoder.decode(parca.substring(i + 1), StandardCharsets.UTF_8);
                // PostgreSQL metinlerde sıfır karakterini kabul etmez
                m.put(URLDecoder.decode(parca.substring(0, i), StandardCharsets.UTF_8), deger.replace("\0", ""));
            }
        } catch (IllegalArgumentException h) {
            throw new BozukIstek("Çözülemeyen değer");
        }
        return m;
    }
}
