package teknikservis.web;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import teknikservis.model.Kullanici;

/** Sunucuda tutulan oturum. Tarayıcıdaki çerez yalnızca tahmin edilemeyen anahtarı taşır. */
public final class Oturum {
    private static final Duration OMUR = Duration.ofHours(8);
    private static final int EN_FAZLA = 10_000;
    private static final Map<String, Oturum> ACIK = new ConcurrentHashMap<>();
    private static final SecureRandom RASTGELE = new SecureRandom();

    public final String anahtar = rastgele();
    /** Formların bu siteden gönderildiğini doğrulayan değer (CSRF'ye karşı). */
    public final String formKodu = rastgele();
    private final Instant bitis = Instant.now().plus(OMUR);

    /** Giriş yapılmamışsa null. */
    public final Kullanici kullanici;

    // Yönlendirmeden sonra bir kez gösterilecek bildirimler
    private String basari, hata;

    private Oturum(Kullanici kullanici) {
        this.kullanici = kullanici;
    }

    public static Oturum ac(Kullanici kullanici) {
        ACIK.values().removeIf(o -> o.bitis.isBefore(Instant.now()));
        // Bellek dolmasın diye sınır aşılırsa giriş yapılmamış oturumlar atılır
        if (ACIK.size() >= EN_FAZLA) ACIK.values().removeIf(o -> o.kullanici == null);
        Oturum o = new Oturum(kullanici);
        ACIK.put(o.anahtar, o);
        return o;
    }

    /** Süresi dolmamış oturumu bulur, yoksa null döndürür. */
    public static Oturum bul(String anahtar) {
        Oturum o = anahtar == null ? null : ACIK.get(anahtar);
        return o == null || o.bitis.isBefore(Instant.now()) ? null : o;
    }

    public void kapat() {
        ACIK.remove(anahtar);
    }

    public synchronized void bildir(String basari, String hata) {
        this.basari = basari;
        this.hata = hata;
    }

    public synchronized String bildirimHtml() {
        String s = "";
        if (basari != null) s += "<p class=\"bildirim basari\" role=\"status\">" + Html.kacis(basari) + "</p>";
        if (hata != null) s += "<p class=\"bildirim hata\" role=\"alert\">" + Html.kacis(hata) + "</p>";
        basari = hata = null;
        return s;
    }

    private static String rastgele() {
        byte[] b = new byte[32];
        RASTGELE.nextBytes(b);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(b);
    }
}
