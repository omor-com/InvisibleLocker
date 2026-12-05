# Invisible Locker v3.1 — Release Notes

## English Version

### Invisible Locker v3.1 (Focus Home Fix, Instant Boot Recovery & One-Time Setup)

**Invisible Locker v3.1** fixes allowed-app visibility on Dedicated Focus Home Mode, hardens instant post-reboot session recovery, and ensures initial onboarding is strictly one-time.

#### What's New in v3.1
- **Fixed Allowed Focus Apps Display & Launching**: Resolved a database cascade-delete issue where allowed apps could disappear from Dedicated Focus Home Mode (`0 ALLOWED`) after session start; all selected apps now reliably show up, launch, and stay usable throughout the timer.
- **Instant Post-Reboot Recovery**: Added immediate `BOOT_COMPLETED`, `USER_UNLOCKED`, `QUICKBOOT_POWERON`, and app-startup reconciliation so active focus locks, Keep-Alive service, and deadline timers resume right as Android boots up.
- **Strictly One-Time Onboarding**: Completed setup is now saved synchronously alongside DataStore, guaranteeing the initial setup steps never appear again on cold restart, process kill, reboot, or updates.
- **Optional Battery Unrestricted Gate**: Sessions can be started even if Battery Unrestricted permission is not granted, while keeping it as an optional stability recommendation.

---

### Invisible Locker v3.0 (Allowlist Focus Edition)

**Invisible Locker v3.0** transforms focus sessions into a true **Allowlist Focus Mode** — instead of listing distracting apps one by one, you choose **only the apps you want to use**, and every other non-essential app stays locked until your countdown finishes.

#### Core v3.0 Features
- **Allowlist Focus Engine**: Only apps selected in your active focus profile remain accessible during a session; all other installed apps are automatically blocked.
- **Dedicated Focus Home Launcher (Mode B)**: Set Invisible Locker as your Default Home Launcher to enter a distraction-free Focus Home displaying **only** your allowed apps, quick Call / Wi-Fi / Bluetooth shortcuts, and a live countdown timer. Switching default Home or Role settings is locked mid-session.
- **Pre-Start Permission Gate**: Automatically checks required permissions (**Accessibility Service**, **Device Admin**, **Notifications**, and **Mode B Default Home**) with 1-tap setup before any timer starts. **Battery Unrestricted** is optional and recommended for OEM background stability.
- **Improved Background Reliability (`Keep-Alive Service`)**: Runs a Play-compliant foreground Keep-Alive service during active sessions and links directly to **App Info -> Battery**.
- **Always-Locked Settings & Unbreakable Timers**: Active timers cannot be cancelled early, and Android Settings, App Uninstaller, and Home-Role switchers remain guarded throughout the entire countdown.
- **Always-Allowed Essentials**: Phone Calls / Default Dialer, Emergency Calls, Wi-Fi, Bluetooth, Mobile Data, Quick Settings (`SystemUI`), Active Keyboards, and runtime permission prompts always remain usable.

#### Developer & Links
- **Developer**: Muhammed Omor (`muhammedomor.dev@gmail.com`)
- **Source Code**: https://github.com/omor-com/InvisibleLocker
- **Support / Donate**: https://www.supportkori.com/muhammedomor

---

## বাংলা সংস্করণ (Bengali Version)

### ইনভিজিবল লকার v3.1 (ফোকাস হোম ফিক্স, তাৎক্ষণিক বুট রিকভারি ও ওয়ান-টাইম সেটআপ)

**ইনভিজিবল লকার v3.1**-এ ডেডিকেটেড ফোকাস হোম স্ক্রিনে অনুমোদিত অ্যাপ না দেখানোর সমস্যা সমাধান করা হয়েছে, ফোন রিস্টার্টের সাথে সাথে তাৎক্ষণিক সুরক্ষা চালু রাখা হয়েছে এবং প্রথমবারের সেটআপ ধাপগুলোকে স্থায়ীভাবে একবারের জন্য সীমাবদ্ধ করা হয়েছে।

#### ভার্সন ৩.১-এর নতুন উন্নতিসমূহ
- **ডেডিকেটেড ফোকাস হোমে নির্বাচিত অ্যাপ সঠিকভাবে প্রদর্শন ও ব্যবহার**: ডাটাবেসের একটি ক্যাসকেড-ডিলিট বাগ সমাধান করা হয়েছে যার কারণে সেশন শুরুর পর ফোকাস হোমে `0 ALLOWED` দেখাত। এখন প্রোফাইলে নির্বাচিত সব অ্যাপ নিয়মিতভাবে দেখাবে এবং কোনো বাধা ছাড়াই ব্যবহার করা যাবে।
- **ফোন চালু হওয়ার সাথে সাথেই অটো-অ্যাক্টিভেশন**: ফোন বন্ধ করে পুনরায় চালু করলে (`BOOT_COMPLETED`, `USER_UNLOCKED`, `QUICKBOOT_POWERON`) অ্যান্ড্রয়েড সিস্টেম চালু হওয়ার সাথে সাথেই সক্রিয় সেশন, কিপ-অ্যালাইভ সার্ভিস ও টাইমার রিকভারি কাজ শুরু করবে।
- **একবারের সেটআপ (One-Time Onboarding)**: প্রথমবার সেটআপ সম্পন্ন করার পর অ্যাপ পুনরায় খোলা, ব্যাকগ্রাউন্ড কিল, ফোন রিস্টার্ট বা আপডেটের পরও আর শুরুর সেটআপ ধাপগুলো ফিরে আসবে না।
- **ঐচ্ছিক ব্যাটারি অপটিমাইজেশন**: ব্যাটারি অপটিমাইজেশন পারমিশন না দেওয়া হলেও সেশন শুরু করা যাবে।

---

### ইনভিজিবল লকার v3.0 (অ্যালাউলিস্ট ফোকাস সংস্করণ)

**ইনভিজিবল লকার v3.0**-তে যুক্ত হয়েছে সম্পূর্ণ **অ্যালাউলিস্ট ফোকাস মোড (Allowlist Focus Mode)** — সেশন চলাকালে **শুধুমাত্র আপনার নির্বাচিত প্রয়োজনীয় অ্যাপগুলোই** ব্যবহার করা যাবে, আর বাকি সব অপ্রয়োজনীয় অ্যাপ টাইমার শেষ না হওয়া পর্যন্ত বন্ধ থাকবে।

#### ডেভেলপার ও লিংকসমূহ
- **ডেভেলপার**: Muhammed Omor (`muhammedomor.dev@gmail.com`)
- **সোর্স কোড**: https://github.com/omor-com/InvisibleLocker
- **সহায়তা / ডোনেট**: https://www.supportkori.com/muhammedomor
