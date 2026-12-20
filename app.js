"use strict";

const DB_NAME = "all-pdf-library";
const DB_VERSION = 1;
const STORE_NAME = "pdfs";
const fileInput = document.querySelector("#file-input");
const searchInput = document.querySelector("#search-input");
const fileList = document.querySelector("#file-list");
const emptyState = document.querySelector("#empty-state");
const emptyTitle = document.querySelector("#empty-title");
const emptyMessage = document.querySelector("#empty-message");
const countBadge = document.querySelector("#file-count");
const dropZone = document.querySelector("#drop-zone");
const toast = document.querySelector("#toast");
const storageNote = document.querySelector("#storage-note");
const storagePermissionButton = document.querySelector("#storage-permission");
const previewDialog = document.querySelector("#preview-dialog");
const previewTitle = document.querySelector("#preview-title");
const pdfFrame = document.querySelector("#pdf-frame");

let database;
let savedFiles = [];
let toastTimer;
let previewUrl;

function openDatabase() {
  return new Promise((resolve, reject) => {
    const request = indexedDB.open(DB_NAME, DB_VERSION);
    request.onupgradeneeded = () => {
      const store = request.result.createObjectStore(STORE_NAME, { keyPath: "id" });
      store.createIndex("addedAt", "addedAt");
    };
    request.onsuccess = () => resolve(request.result);
    request.onerror = () => reject(request.error || new Error("Could not open browser storage."));
    request.onblocked = () => reject(new Error("Browser storage is busy in another tab. Close other All-PDF tabs and try again."));
  });
}

function requestResult(request) {
  return new Promise((resolve, reject) => {
    request.onsuccess = () => resolve(request.result);
    request.onerror = () => reject(request.error || new Error("Browser storage request failed."));
  });
}

function getStore(mode = "readonly") {
  return database.transaction(STORE_NAME, mode).objectStore(STORE_NAME);
}

function formatBytes(bytes) {
  if (bytes < 1024) return `${bytes} B`;
  const units = ["KB", "MB", "GB"];
  let value = bytes / 1024;
  let unitIndex = 0;
  while (value >= 1024 && unitIndex < units.length - 1) {
    value /= 1024;
    unitIndex += 1;
  }
  return `${value.toFixed(value >= 10 ? 0 : 1)} ${units[unitIndex]}`;
}

function formatDate(timestamp) {
  return new Intl.DateTimeFormat(undefined, { dateStyle: "medium" }).format(new Date(timestamp));
}

function showToast(message) {
  toast.textContent = message;
  toast.classList.add("is-visible");
  clearTimeout(toastTimer);
  toastTimer = setTimeout(() => toast.classList.remove("is-visible"), 3200);
}

async function loadFiles() {
  savedFiles = await requestResult(getStore().getAll());
  savedFiles.sort((a, b) => b.addedAt - a.addedAt);
  renderFiles();
  updateStorageNote();
}

function renderFiles() {
  const query = searchInput.value.trim().toLocaleLowerCase();
  const visibleFiles = savedFiles.filter((file) => file.name.toLocaleLowerCase().includes(query));
  fileList.replaceChildren();
  countBadge.textContent = String(savedFiles.length);
  emptyState.hidden = visibleFiles.length !== 0;

  if (savedFiles.length === 0) {
    emptyTitle.textContent = "Your library is ready";
    emptyMessage.textContent = "Add a PDF to keep it safe and easy to find on this device.";
  } else if (visibleFiles.length === 0) {
    emptyTitle.textContent = "No matching PDFs";
    emptyMessage.textContent = "Try another search, or clear the search box.";
  }

  for (const file of visibleFiles) {
    const card = document.createElement("article");
    card.className = "file-card";

    const icon = document.createElement("span");
    icon.className = "file-icon";
    icon.textContent = "PDF";
    icon.setAttribute("aria-hidden", "true");

    const info = document.createElement("div");
    info.className = "file-info";
    const name = document.createElement("p");
    name.className = "file-name";
    name.textContent = file.name;
    const meta = document.createElement("p");
    meta.className = "file-meta";
    meta.textContent = `${formatBytes(file.size)} · Added ${formatDate(file.addedAt)}`;
    info.append(name, meta);

    const actions = document.createElement("div");
    actions.className = "file-actions";
    actions.append(
      makeAction("Open", "Open", () => previewFile(file)),
      makeAction("Download", "↓", () => downloadFile(file)),
      makeAction("Share", "↗", () => shareFile(file)),
      makeAction("Delete", "×", () => deleteFile(file))
    );
    card.append(icon, info, actions);
    fileList.append(card);
  }
}

function makeAction(label, symbol, handler) {
  const button = document.createElement("button");
  button.type = "button";
  button.className = "action-button";
  if (label === "Open") button.classList.add("action-button-text");
  button.textContent = symbol;
  button.setAttribute("aria-label", `${label} PDF`);
  button.title = label;
  button.addEventListener("click", handler);
  return button;
}

async function updateStorageNote() {
  storagePermissionButton.hidden = true;
  try {
    if (!navigator.storage) {
      storageNote.textContent = "Browser storage is unavailable";
      return;
    }

    const persisted = typeof navigator.storage.persisted === "function"
      ? await navigator.storage.persisted()
      : false;
    storageNote.textContent = persisted
      ? "Saved PDFs are protected from automatic storage cleanup"
      : "Saved PDFs are stored in this browser";
    storagePermissionButton.hidden = persisted || typeof navigator.storage.persist !== "function";

    if (typeof navigator.storage.estimate === "function") {
      const { usage, quota } = await navigator.storage.estimate();
      if (Number.isFinite(usage) && Number.isFinite(quota) && quota > 0) {
        storageNote.textContent += ` · ${formatBytes(usage)} of ${formatBytes(quota)} used`;
      }
    }
  } catch (error) {
    storageNote.textContent = "Could not check browser storage permissions";
    showToast(error.message || "Could not check browser storage permissions.");
  }
}

async function requestPersistentStorage() {
  storagePermissionButton.disabled = true;
  try {
    const granted = await navigator.storage.persist();
    if (granted) {
      showToast("Browser storage protection is enabled for saved PDFs.");
    } else {
      showToast("The browser did not grant storage protection. Download backups of important PDFs.");
    }
    await updateStorageNote();
  } catch (error) {
    showToast(error.message || "Could not request storage protection. Download backups of important PDFs.");
  } finally {
    storagePermissionButton.disabled = false;
  }
}

async function isPdf(file) {
  if (!file || file.size < 5) return false;
  const header = new TextDecoder().decode(await file.slice(0, 1024).arrayBuffer());
  return header.includes("%PDF-");
}

function createFileId() {
  return globalThis.crypto?.randomUUID?.() || `${Date.now()}-${Math.random().toString(36).slice(2)}`;
}

async function addFiles(fileCollection) {
  const files = Array.from(fileCollection);
  let added = 0;
  const errors = [];
  const availableFiles = [];

  for (const file of files) {
    if (!file.name.toLocaleLowerCase().endsWith(".pdf") || !(await isPdf(file))) {
      errors.push(`${file.name}: not a valid PDF`);
      continue;
    }

    const duplicate = savedFiles.find((saved) =>
      saved.name === file.name && saved.size === file.size && saved.lastModified === file.lastModified
    );
    if (duplicate) {
      availableFiles.push(duplicate);
      continue;
    }

    try {
      const record = {
        id: createFileId(),
        name: file.name,
        size: file.size,
        type: "application/pdf",
        addedAt: Date.now(),
        lastModified: file.lastModified,
        blob: file
      };
      await requestResult(getStore("readwrite").add(record));
      savedFiles.push(record);
      availableFiles.push(record);
      added += 1;
    } catch (error) {
      errors.push(`${file.name}: ${error?.name === "QuotaExceededError" ? "not enough browser storage" : "could not be saved"}`);
    }
  }

  savedFiles.sort((a, b) => b.addedAt - a.addedAt);
  renderFiles();
  updateStorageNote();
  if (added && errors.length) showToast(`${added} PDF${added === 1 ? "" : "s"} saved. ${errors.join("; ")}`);
  else if (added) showToast(`${added} PDF${added === 1 ? "" : "s"} saved on this device.`);
  else if (errors.length) showToast(errors.join("; "));
  return availableFiles;
}

function createObjectUrl(file) {
  return URL.createObjectURL(new Blob([file.blob], { type: "application/pdf" }));
}

function previewFile(file) {
  if (previewUrl) URL.revokeObjectURL(previewUrl);
  previewUrl = createObjectUrl(file);
  previewTitle.textContent = file.name;
  pdfFrame.src = previewUrl;
  previewDialog.showModal();
}

function downloadFile(file) {
  const url = createObjectUrl(file);
  const link = document.createElement("a");
  link.href = url;
  link.download = file.name;
  document.body.append(link);
  link.click();
  link.remove();
  setTimeout(() => URL.revokeObjectURL(url), 1000);
}

async function shareFile(file) {
  const shareFileObject = new File([file.blob], file.name, { type: "application/pdf" });
  if (navigator.share && (!navigator.canShare || navigator.canShare({ files: [shareFileObject] }))) {
    try {
      await navigator.share({ files: [shareFileObject], title: file.name });
    } catch (error) {
      if (error?.name !== "AbortError") showToast("Could not open the share sheet. Try downloading the PDF instead.");
    }
    return;
  }
  downloadFile(file);
  showToast("Sharing is not supported here. The PDF was downloaded so you can attach it to a message.");
}

async function deleteFile(file) {
  if (!window.confirm(`Remove "${file.name}" from this device?`)) return;
  try {
    await requestResult(getStore("readwrite").delete(file.id));
    savedFiles = savedFiles.filter((saved) => saved.id !== file.id);
    renderFiles();
    updateStorageNote();
    showToast("PDF removed from this device.");
  } catch {
    showToast("Could not remove this PDF. Please try again.");
  }
}

fileInput.addEventListener("change", async (event) => {
  await addFiles(event.target.files);
  fileInput.value = "";
});

searchInput.addEventListener("input", renderFiles);

document.addEventListener("keydown", (event) => {
  if (event.key === "/" && !event.ctrlKey && !event.metaKey && !event.altKey && document.activeElement !== searchInput) {
    event.preventDefault();
    searchInput.focus();
  }
});

for (const eventName of ["dragenter", "dragover"]) {
  dropZone.addEventListener(eventName, (event) => {
    event.preventDefault();
    dropZone.classList.add("is-dragging");
  });
}

for (const eventName of ["dragleave", "drop"]) {
  dropZone.addEventListener(eventName, (event) => {
    event.preventDefault();
    dropZone.classList.remove("is-dragging");
  });
}

dropZone.addEventListener("drop", async (event) => {
  await addFiles(event.dataTransfer.files);
});

storagePermissionButton.addEventListener("click", requestPersistentStorage);

document.querySelector("#close-preview").addEventListener("click", () => previewDialog.close());
previewDialog.addEventListener("close", () => {
  pdfFrame.removeAttribute("src");
  if (previewUrl) URL.revokeObjectURL(previewUrl);
  previewUrl = undefined;
});

const databaseReady = openDatabase()
  .then(async (db) => {
    database = db;
    await loadFiles();
    return true;
  })
  .catch((error) => {
    showToast(error.message || "Could not open browser storage. Try another browser or enable site storage.");
    emptyTitle.textContent = "Browser storage is unavailable";
    emptyMessage.textContent = "Allow this site to use storage, then reload to save PDFs.";
    storageNote.textContent = "Storage unavailable";
    fileInput.disabled = true;
    return false;
  });

if ("launchQueue" in window && typeof window.launchQueue.setConsumer === "function") {
  window.launchQueue.setConsumer(async (launchParams) => {
    if (!launchParams.files?.length) return;
    if (!(await databaseReady)) {
      showToast("Could not open the selected PDF because browser storage is unavailable.");
      return;
    }

    const files = [];
    for (const handle of launchParams.files) {
      try {
        files.push(await handle.getFile());
      } catch {
        showToast("Could not access a selected PDF. Choose the file again from your device.");
      }
    }

    const availableFiles = await addFiles(files);
    if (availableFiles.length) previewFile(availableFiles[0]);
  });
}

if ("serviceWorker" in navigator && (location.protocol === "https:" || location.hostname === "localhost" || location.hostname === "127.0.0.1")) {
  window.addEventListener("load", () => {
    navigator.serviceWorker.register("./sw.js").catch(() => {
      showToast("Offline installation is unavailable right now. You can still use the app online.");
    });
  });
}
