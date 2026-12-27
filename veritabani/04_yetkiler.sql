-- ============================================================
-- 04: Uygulamanın bağlandığı veritabanı kullanıcısı ve yetkileri
-- Uygulama "postgres" süper kullanıcısıyla değil, sınırlı bu hesapla bağlanır.
-- ============================================================
SET client_encoding = 'UTF8';

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'servis_app') THEN
        CREATE ROLE servis_app LOGIN PASSWORD 'servis_app_yerel';
    END IF;
END $$;

GRANT USAGE ON SCHEMA public TO servis_app;
GRANT SELECT ON ALL TABLES IN SCHEMA public TO servis_app;       -- v_servis_ozet dahil
GRANT INSERT, UPDATE, DELETE ON kullanicilar, personeller, musteriler, cihazlar TO servis_app;
GRANT INSERT ON markalar TO servis_app;

-- Servis kaydı yalnızca prosedürle açılır, durumu yalnızca prosedürle değişir.
-- Uygulama tablo üzerinde doğrudan yalnızca şu iki sütunu güncelleyebilir:
GRANT UPDATE (ariza_aciklamasi, teknisyen_id) ON servis_kayitlari TO servis_app;
GRANT DELETE ON servis_kayitlari, servis_islemleri TO servis_app;

-- durum_gecmisi için yazma yetkisi verilmez; tabloyu tetikleyici doldurur.
REVOKE EXECUTE ON PROCEDURE sp_servis_kaydi_ac, sp_durum_degistir, sp_islem_ekle FROM PUBLIC;
GRANT  EXECUTE ON PROCEDURE sp_servis_kaydi_ac, sp_durum_degistir, sp_islem_ekle TO servis_app;
