# All-PDF

A lightweight, installable PDF library that saves files in your browser on this device. It does not upload documents to a server.

## Use it

Run the app on `localhost` (for example, `python3 -m http.server 8000`) or serve this folder from a static web host. For installation and offline use, deploy it over HTTPS (or use `localhost`), then choose **Install app** in your browser.

Add PDF files to save them in this browser, search your library, preview a file, download a copy, or share it using your device's share sheet when supported. Browser storage is device- and browser-specific; clearing site data can remove saved PDFs, so keep a separate backup for important files.

## Deploy

This is a static web app with no build step or external dependencies. It can be hosted on GitHub Pages or any HTTPS static host. The service worker caches the app shell for offline use after the first visit.
