package teknikservis.model;

import java.util.EnumSet;
import java.util.Set;

/** roller tablosundaki roller; numara tablodaki rol_id değeridir. */
public enum Rol {
    YONETICI(1, "Yönetici"),
    PERSONEL(2, "Servis Personeli"),
    TEKNISYEN(3, "Teknisyen"),
    MUSTERI(4, "Müşteri");

    /** Bütün müşteri, cihaz ve servis kayıtlarını yönetebilen roller. */
    public static final Set<Rol> KAYIT_YONETENLER = EnumSet.of(YONETICI, PERSONEL);

    public final int id;
    public final String ad;

    Rol(int id, String ad) {
        this.id = id;
        this.ad = ad;
    }

    public static Rol bul(int id) {
        for (Rol r : values()) if (r.id == id) return r;
        throw new IllegalArgumentException("Bilinmeyen rol: " + id);
    }
}
