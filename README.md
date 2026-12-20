# All-PDF

A lightweight, installable PDF library that saves files in your browser on this device. It does not upload documents to a server.

## Use it

Run the app on `localhost` (for example, `python3 -m http.server 8000`) or serve this folder from a static web host. For installation and offline use, deploy it over HTTPS (or use `localhost`), then choose **Install app** in your browser.

Add PDF files to save them in this browser, search your library, preview a file, download a copy, or share it using your device's share sheet when supported. File access is granted per file through the browser's file picker; the app cannot access your device files without your selection. Use **Protect saved PDFs** to ask the browser to prevent automatic cleanup of app storage, where supported. This does not prevent removal if you clear site data or uninstall/clear the browser. Keep backups of important documents.

On Android, install the app from a supported browser's install menu. The app declares PDF file handling, so browsers that support installed-web-app file handlers can offer All-PDF when opening a PDF; Android and browser versions decide whether it appears in **Open with**. If it is not listed, open All-PDF and use **Add PDFs** instead.

## Android APK

The native Android app registers for PDF files opened with **Open with** and PDF files shared from another app. It uses Android's document picker and PDF renderer; it does not request broad device storage access. Download the installable debug APK from the **All-PDF Android APK** artifact on the latest successful [Android APK workflow run](https://github.com/KodeDev1/All-PDF/actions/workflows/android-apk.yml). Android may ask you to allow installation from your browser or file manager. After installation, choose All-PDF when opening a PDF and select **Always** if you want it to be the default.

## Deploy

This is a static web app with no build step or external dependencies. It can be hosted on GitHub Pages or any HTTPS static host. The service worker caches the app shell for offline use after the first visit.
