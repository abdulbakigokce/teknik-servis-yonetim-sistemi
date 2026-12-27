package teknikservis.model;

import java.time.LocalDateTime;

public record DurumGecmisi(String eski, String yeni, LocalDateTime zaman, String kullanici) { }
