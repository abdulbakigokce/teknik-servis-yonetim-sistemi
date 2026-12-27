package teknikservis.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record ServisIslemi(int no, String aciklama, BigDecimal ucret, LocalDateTime tarih) { }
