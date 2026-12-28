ساخت APK
1) در GitHub یک مخزن خصوصی (Private) جدید بساز.
2) همهٔ محتویات این پوشه را داخلش آپلود کن. پوشهٔ .github هم باید باشد.
   اگر آپلود نشد: Add file > Create new file، اسم را .github/workflows/build.yml بگذار و متن فایل را بچسبان.
3) تب Actions > Build APK > آخرین اجرا > VidPik-apk را دانلود و از حالت zip خارج کن.
4) نام app-release.apk را به VidPik.apk تغییر بده و در سایت جای app/VidPik.apk بگذار.

مهم
- فایل app/vidpik.jks کلید امضای اپ است. از آن پشتیبان بگیر و عمومی‌اش نکن.
- رمز کلید داخل app/build.gradle است.
- این پوشه را داخل مخزن سایت نگذار.
- برای نسخه‌های بعدی، عدد versionCode را بالا ببر.
