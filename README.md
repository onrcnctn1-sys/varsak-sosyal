# Reber Alarm

24/48 (ayrıca 24/72 ve 24/24) nöbet düzenine göre yalnızca nöbet günlerinde çalan Android alarm uygulaması.

## Özellikler
- Nöbete girdiğin herhangi bir günü ve alarm saatini seçersin, uygulama sonraki tüm nöbet günlerini kendisi hesaplar.
- Alarm kilit ekranında tam ekran açılır, ses + titreşim ile çalar. **Kapat** ve **Ertele** düğmeleri vardır (erteleme 5/10/15/20 dk).
- Alarm sesi çok kısıksa duyulabilir seviyeye çıkarılır. 10 dakika kapatılmazsa otomatik ertelenir.
- "Sıradaki nöbeti atla" ile izin/rapor günlerinde alarm çalmaz, sonraki nöbette yine çalar.
- Yaklaşan 10 nöbet günü listelenir.
- Telefon yeniden başlatılınca alarm kendiliğinden yeniden kurulur.
- Eksik izin varsa (bildirim, tam zamanlı alarm, pil kısıtlaması) uygulama uyarır ve tek dokunuşla ayara götürür.
- Android 8.0 ve üzeri.

## APK nasıl alınır (bilgisayarda Android Studio gerekmez)
1. https://github.com adresinde ücretsiz bir hesap aç (varsa giriş yap).
2. Sağ üstteki **+** → **New repository**. Ad: `reber-alarm`. **Public** seçersen APK linkini herkesle paylaşabilirsin. **Create repository**'ye bas.
3. Açılan sayfada **uploading an existing file** bağlantısına tıkla. Bu zip'in içindeki **ReberAlarm klasörünün içeriğini** (app, .github, build.gradle, ... hepsini) sürükleyip bırak, **Commit changes**'a bas.
   - Not: `.github` gizli klasördür. Görünmüyorsa dosya gezgininde gizli dosyaları göster ya da klasörü olduğu gibi sürükle.
4. Üstteki **Actions** sekmesine geç. "Reber Alarm APK" işi yaklaşık 3–5 dakikada yeşil tik olur.
5. Depo ana sayfasında sağdaki **Releases** bölümünde `ReberAlarm.apk` çıkar. Bu sayfanın linkini telefonlara gönder.

## Telefona kurulum
1. Telefonda Releases linkini aç ve `ReberAlarm.apk`'ya dokunarak indir.
2. Açarken "bilinmeyen kaynaklardan yükleme" izni istenirse tarayıcıya izin ver.
3. Uygulamayı aç; bildirim iznine **İzin ver** de. Sarı uyarı kutusu çıkarsa düğmeye basıp ayarı aç (kutu kaybolana kadar).
4. Nöbet düzenini, nöbete girdiğin bir günü ve alarm saatini seç.
5. **Alarmı şimdi test et** ile sesin ve kilit ekranının çalıştığını kontrol et.

### Xiaomi / Huawei / Oppo / Samsung için önemli
Bu markalar arka plandaki uygulamaları kapatabilir. Ayarlar → Uygulamalar → Reber Alarm altında:
- **Otomatik başlatma**: açık
- **Pil**: Kısıtlama yok
- Xiaomi'de ayrıca **Kilit ekranında göster** ve **Açılır pencereleri göster** izinleri.

## Güncelleme
Kodda değişiklik yapıp GitHub'a yüklediğinde yeni bir APK otomatik oluşur. Tüm sürümler aynı anahtarla (`app/reber.keystore`) imzalandığı için telefona, eski sürümü silmeden üstüne kurulur ve ayarlar korunur.
