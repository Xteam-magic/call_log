# salam | — Android + Backend + Web Dashboard

این نسخه برای سناریوی «گوشی مستقل از لپ‌تاپ» آماده شده است.

## معماری

```text
Android Phone --Internet--> FastAPI Backend <--Browser-- Laptop
                                  |
                                  +--> SQLite
                                  +--> Excel snapshots
                                  +--> Web Dashboard
```

گوشی لازم نیست با کابل USB به لپ‌تاپ وصل باشد. برای تست روی یک شبکه محلی، گوشی و لپ‌تاپ فقط باید به یک Wi‑Fi دسترسی داشته باشند. برای استفاده از راه دور، Backend را روی یک سرور دارای HTTPS اجرا کنید.

## امکانات نسخه نهایی

- نام اپ: `salam |`
- لوگو: لوگوی ارائه‌شده در گفتگو
- رضایت و مجوز `READ_CALL_LOG` به‌صورت دستی توسط کاربر Android
- فقط تماس‌های ورودی و خروجی
- ارسال تماس‌های جدید به Backend
- جلوگیری از ثبت تکراری یک تماس در Backend
- یک Sync فوری بعد از فعال‌سازی برای تست سریع
- سپس Sync دوره‌ای هر ۳ ساعت با WorkManager
- ساخت Excel بعد از دریافت تماس جدید
- ساخت خودکار snapshot Excel هر ۳ ساعت در Backend، حتی اگر در آن بازه تماس جدیدی دریافت نشده باشد
- داشبورد وب با بروزرسانی خودکار هر ۵ ثانیه
- آمار کل، ورودی، خروجی و آخرین تماس
- دانلود آخرین Excel از داخل داشبورد

## اجرای Backend روی Windows

```bat
cd backend
python -m venv .venv
.venv\Scripts\activate
pip install -r requirements.txt
python -m uvicorn main:app --host 0.0.0.0 --port 8000
```

بعد در همان لپ‌تاپ باز کنید:

```text
http://127.0.0.1:8000
```

برای پیدا کردن IP لپ‌تاپ در شبکه:

```bat
ipconfig
```

مثلاً اگر IPv4 لپ‌تاپ `192.168.1.10` بود، داخل اپ گوشی وارد کنید:

```text
http://192.168.1.10:8000
```

سپس از مرورگر لپ‌تاپ نیز باز کنید:

```text
http://192.168.1.10:8000
```

اگر Windows Firewall سؤال کرد، دسترسی Python/Port 8000 را برای شبکه خصوصی مجاز کنید.

## ساخت APK با Codemagic (بدون Android Studio)

این ریپو یک `codemagic.yaml` در Root و یک لانچر `android/gradlew` دارد. در Codemagic ورک‌فلو `salam-android-debug` را اجرا کنید. خروجی `app-debug.apk` از قسمت Artifacts قابل دانلود است.

برای اجرای محلی در صورت داشتن JDK/Gradle هم می‌توان از پوشه `android` و فایل `gradlew` استفاده کرد.

است.

## ترتیب تست پیشنهادی

1. Backend را روی لپ‌تاپ اجرا کنید.
2. Dashboard را روی لپ‌تاپ باز کنید.
3. APK را روی گوشی نصب کنید.
4. آدرس Backend لپ‌تاپ را داخل اپ وارد کنید.
5. روی «شروع و درخواست مجوز» بزنید.
6. کاربر گوشی در Android مجوز سابقه تماس را دستی تأیید کند.
7. یک تماس ورودی و یک تماس خروجی آزمایشی بگیرید.
8. Sync فوری بعد از فعال‌سازی باید داده‌های جدید را به Backend بفرستد.
9. Dashboard ظرف چند ثانیه/پس از دریافت داده بروزرسانی می‌شود.
10. بعد از آن WorkManager چرخه ۳ ساعته را ادامه می‌دهد.

## نکته مهم Android

`READ_CALL_LOG` یک مجوز حساس است و Android/سیاست نصب دستگاه ممکن است اعطای آن را محدود کند. این پروژه هیچ محدودیتی را دور نمی‌زند و فقط از مسیر مجوز رسمی Android استفاده می‌کند. روی دستگاهی تست کنید که Android اجازه اعطای این مجوز به اپ را بدهد.

همچنین WorkManager اجرای دقیق روی یک دقیقه خاص را تضمین نمی‌کند؛ «۳ ساعت» فاصله دوره‌ای است و ممکن است Android با توجه به Doze، باتری و شرایط سیستم اجرای Worker را کمی جابه‌جا کند.

## Online APK build (no Android Studio)

This repository includes `codemagic.yaml`. Upload the repository to GitHub, connect it to Codemagic, and run the `salam-android-debug` workflow. The resulting `app-debug.apk` is available as a downloadable build artifact.

See `CODEMAGIC.md` for the exact steps.
