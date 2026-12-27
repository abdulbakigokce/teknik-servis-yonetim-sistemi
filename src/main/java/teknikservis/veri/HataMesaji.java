package teknikservis.veri;

import java.sql.SQLException;
import org.postgresql.util.PSQLException;
import org.postgresql.util.ServerErrorMessage;

/** PostgreSQL hatalarını kullanıcının anlayacağı Türkçe mesajlara çevirir. */
public final class HataMesaji {
    private HataMesaji() { }

    /** Bir iş kuralı ihlaliyse mesajını döndürür; beklenmeyen bir hataysa olduğu gibi yeniden fırlatır. */
    public static String cevir(SQLException h) throws SQLException {
        ServerErrorMessage s = h instanceof PSQLException p ? p.getServerErrorMessage() : null;
        if (s == null || s.getSQLState() == null) throw h;
        return switch (s.getSQLState()) {
            case "P0001" -> s.getMessage();                       // prosedür ve tetikleyici mesajları
            case "23505" -> tekillik(s.getConstraint());
            case "23503" -> bagliKayit(s.getTable());
            case "23514" -> "ck_servis_teknisyen".equals(s.getConstraint())
                    ? "İncelemesi başlamış bir kayıt teknisyensiz bırakılamaz."
                    : "Girilen bilgilerden biri veritabanı kuralına uymuyor.";
            case "22003" -> "Girilen sayı çok büyük.";
            case "22001" -> "Girilen metin çok uzun.";
            default -> throw h;
        };
    }

    private static String tekillik(String kisit) {
        String k = kisit == null ? "" : kisit;
        if (k.contains("telefon")) return "Bu telefon numarası başka bir kayıtta kullanılıyor.";
        if (k.contains("eposta")) return "Bu e-posta adresi başka bir müşteride kayıtlı.";
        if (k.contains("seri_no")) return "Bu seri numarası başka bir cihazda kayıtlı.";
        if (k.contains("kullanici_adi")) return "Bu kullanıcı adı alınmış.";
        return "Aynı bilgiyle kayıtlı başka bir satır var.";
    }

    private static String bagliKayit(String tablo) {
        if ("cihazlar".equals(tablo)) return "Müşteriye ait cihaz kaydı olduğu için silinemez. Önce cihazlarını silin.";
        if ("servis_kayitlari".equals(tablo)) return "Bu kayda bağlı servis kaydı olduğu için silinemez.";
        return "Bağlı başka kayıtlar olduğu için işlem yapılamadı.";
    }

    /** Hata, veritabanına ulaşılamadığını mı gösteriyor? */
    public static boolean baglantiHatasi(SQLException h) {
        String d = h.getSQLState();
        // 08: bağlantı yok, 28: giriş reddi, 53: kaynak yetersiz, 57: sunucu kapanıyor, 3D000: veritabanı yok
        return d != null && (d.startsWith("08") || d.startsWith("28") || d.startsWith("53")
                || d.startsWith("57") || d.equals("3D000"));
    }
}
