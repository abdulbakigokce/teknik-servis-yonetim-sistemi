package teknikservis.model;

public record Cihaz(int id, int musteriId, int turId, String marka, String model, String seriNo,
                    String musteri, String tur, int servisSayisi) {
    public String cihazAdi() {
        return marka + " " + model;
    }
}
