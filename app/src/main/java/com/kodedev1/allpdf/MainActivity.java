package com.kodedev1.allpdf;

import android.app.Activity;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.pdf.PdfRenderer;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;

public final class MainActivity extends Activity {
    private static final int REQUEST_OPEN_PDF = 1001;
    private static final int INK = Color.rgb(27, 32, 50);
    private static final int MUTED = Color.rgb(115, 123, 145);
    private static final int PURPLE = Color.rgb(107, 92, 231);
    private static final int PAGE_WHITE = Color.WHITE;

    private TextView statusText;
    private TextView fileNameText;
    private TextView pageCountText;
    private ImageView pageImage;
    private ScrollView pageScroll;
    private Button previousButton;
    private Button nextButton;
    private PdfRenderer renderer;
    private PdfRenderer.Page currentPage;
    private Bitmap pageBitmap;
    private File currentFile;
    private int pageIndex;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        buildScreen();
        handleIncomingIntent(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleIncomingIntent(intent);
    }

    @Override
    protected void onDestroy() {
        closeDocument();
        super.onDestroy();
    }

    private void buildScreen() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(20), dp(18), dp(20), dp(12));
        root.setBackgroundColor(Color.rgb(246, 247, 251));

        TextView title = new TextView(this);
        title.setText("All-PDF");
        title.setTextColor(INK);
        title.setTextSize(25);
        title.setTypeface(null, 1);
        root.addView(title, matchWrap());

        TextView subtitle = new TextView(this);
        subtitle.setText("Open and read PDF files on your device.");
        subtitle.setTextColor(MUTED);
        subtitle.setTextSize(14);
        LinearLayout.LayoutParams subtitleParams = matchWrap();
        subtitleParams.topMargin = dp(4);
        root.addView(subtitle, subtitleParams);

        Button openButton = new Button(this);
        openButton.setText("Open PDF");
        openButton.setAllCaps(false);
        openButton.setTextColor(Color.WHITE);
        openButton.setBackgroundTintList(android.content.res.ColorStateList.valueOf(PURPLE));
        LinearLayout.LayoutParams openParams = matchWrap();
        openParams.topMargin = dp(16);
        root.addView(openButton, openParams);
        openButton.setOnClickListener(view -> choosePdf());

        fileNameText = new TextView(this);
        fileNameText.setText("No PDF open");
        fileNameText.setTextColor(INK);
        fileNameText.setTextSize(14);
        fileNameText.setMaxLines(2);
        LinearLayout.LayoutParams nameParams = matchWrap();
        nameParams.topMargin = dp(12);
        root.addView(fileNameText, nameParams);

        statusText = new TextView(this);
        statusText.setText("Choose a PDF or open one from another app.");
        statusText.setTextColor(MUTED);
        statusText.setTextSize(12);
        LinearLayout.LayoutParams statusParams = matchWrap();
        statusParams.topMargin = dp(4);
        root.addView(statusText, statusParams);

        pageScroll = new ScrollView(this);
        pageScroll.setFillViewport(true);
        pageScroll.setBackgroundColor(Color.rgb(232, 234, 241));
        LinearLayout.LayoutParams scrollParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        scrollParams.topMargin = dp(14);
        scrollParams.bottomMargin = dp(10);
        root.addView(pageScroll, scrollParams);

        pageImage = new ImageView(this);
        pageImage.setAdjustViewBounds(true);
        pageImage.setScaleType(ImageView.ScaleType.FIT_CENTER);
        pageImage.setBackgroundColor(PAGE_WHITE);
        pageScroll.addView(pageImage, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout pageControls = new LinearLayout(this);
        pageControls.setGravity(Gravity.CENTER_VERTICAL);
        pageControls.setOrientation(LinearLayout.HORIZONTAL);
        root.addView(pageControls, matchWrap());

        previousButton = new Button(this);
        previousButton.setText("Previous");
        previousButton.setAllCaps(false);
        pageControls.addView(previousButton, new LinearLayout.LayoutParams(0, dp(48), 1f));
        previousButton.setOnClickListener(view -> showPage(pageIndex - 1));

        pageCountText = new TextView(this);
        pageCountText.setGravity(Gravity.CENTER);
        pageCountText.setTextColor(INK);
        pageCountText.setTextSize(13);
        pageControls.addView(pageCountText, new LinearLayout.LayoutParams(0, dp(48), 1f));

        nextButton = new Button(this);
        nextButton.setText("Next");
        nextButton.setAllCaps(false);
        pageControls.addView(nextButton, new LinearLayout.LayoutParams(0, dp(48), 1f));
        nextButton.setOnClickListener(view -> showPage(pageIndex + 1));

        setContentView(root);
        updatePageControls();
    }

    private LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private void choosePdf() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("application/pdf");
        try {
            startActivityForResult(intent, REQUEST_OPEN_PDF);
        } catch (android.content.ActivityNotFoundException error) {
            statusText.setText("No file picker is available on this device.");
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQUEST_OPEN_PDF && resultCode == RESULT_OK && data != null) {
            openPdf(data.getData());
        }
    }

    private void handleIncomingIntent(Intent intent) {
        if (intent == null) return;
        Uri uri = null;
        if (Intent.ACTION_VIEW.equals(intent.getAction())) {
            uri = intent.getData();
        } else if (Intent.ACTION_SEND.equals(intent.getAction())) {
            if (Build.VERSION.SDK_INT >= 33) {
                uri = intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri.class);
            } else {
                //noinspection deprecation
                uri = intent.getParcelableExtra(Intent.EXTRA_STREAM);
            }
        } else if (Intent.ACTION_SEND_MULTIPLE.equals(intent.getAction())) {
            if (Build.VERSION.SDK_INT >= 33) {
                java.util.ArrayList<Uri> uris = intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri.class);
                if (uris != null && !uris.isEmpty()) uri = uris.get(0);
            } else {
                //noinspection deprecation
                java.util.ArrayList<Uri> uris = intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM);
                if (uris != null && !uris.isEmpty()) uri = uris.get(0);
            }
        }
        if (uri != null) openPdf(uri);
    }

    private void openPdf(Uri uri) {
        if (uri == null) {
            statusText.setText("The selected PDF could not be opened.");
            return;
        }

        statusText.setText("Opening PDF…");
        closeDocument();
        File incoming = new File(getCacheDir(), "incoming.pdf");
        try (InputStream input = getContentResolver().openInputStream(uri);
             FileOutputStream output = new FileOutputStream(incoming, false)) {
            if (input == null) throw new IOException("The selected file could not be read.");
            byte[] buffer = new byte[32 * 1024];
            int count;
            while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
            output.getFD().sync();

            currentFile = incoming;
            descriptor = android.os.ParcelFileDescriptor.open(
                    incoming, android.os.ParcelFileDescriptor.MODE_READ_ONLY);
            renderer = new PdfRenderer(descriptor);
            String displayName = queryDisplayName(uri);
            fileNameText.setText(displayName == null ? "PDF document" : displayName);
            statusText.setText("PDF opened on this device.");
            pageIndex = 0;
            showPage(pageIndex);
        } catch (Exception error) {
            closeDocument();
            incoming.delete();
            fileNameText.setText("No PDF open");
            statusText.setText("Could not open this file. Choose a valid PDF and try again.");
            Toast.makeText(this, "Unable to open PDF", Toast.LENGTH_SHORT).show();
        }
    }

    private String queryDisplayName(Uri uri) {
        try (Cursor cursor = getContentResolver().query(uri,
                new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                int column = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (column >= 0) return cursor.getString(column);
            }
        } catch (Exception ignored) {
            return null;
        }
        return null;
    }

    private android.os.ParcelFileDescriptor descriptor;

    private void showPage(int index) {
        if (renderer == null || index < 0 || index >= renderer.getPageCount()) return;

        try {
            if (currentPage != null) currentPage.close();
            if (pageBitmap != null) {
                pageBitmap.recycle();
                pageBitmap = null;
            }

            currentPage = renderer.openPage(index);
            pageIndex = index;
            int availableWidth = Math.max(1, getResources().getDisplayMetrics().widthPixels - dp(40));
            double scale = Math.min(1.0, Math.min(2200.0 / currentPage.getWidth(),
                    5000.0 / currentPage.getHeight()));
            int width = Math.max(1, Math.min(availableWidth, (int) Math.round(currentPage.getWidth() * scale)));
            int height = Math.max(1, (int) Math.round(currentPage.getHeight() * (width / (double) currentPage.getWidth())));
            pageBitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
            pageBitmap.eraseColor(Color.WHITE);
            currentPage.render(pageBitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);
            pageImage.setImageBitmap(pageBitmap);
            pageScroll.post(() -> pageScroll.scrollTo(0, 0));
            pageCountText.setText((pageIndex + 1) + " / " + renderer.getPageCount());
            updatePageControls();
        } catch (Exception error) {
            statusText.setText("Could not render this PDF page.");
        }
    }

    private void updatePageControls() {
        boolean hasDocument = renderer != null;
        if (previousButton != null) previousButton.setEnabled(hasDocument && pageIndex > 0);
        if (nextButton != null) nextButton.setEnabled(hasDocument && pageIndex < renderer.getPageCount() - 1);
        if (pageCountText != null) {
            pageCountText.setText(hasDocument ? (pageIndex + 1) + " / " + renderer.getPageCount() : "No PDF");
        }
    }

    private void closeDocument() {
        if (currentPage != null) {
            currentPage.close();
            currentPage = null;
        }
        if (renderer != null) {
            renderer.close();
            renderer = null;
        }
        if (descriptor != null) {
            try {
                descriptor.close();
            } catch (IOException ignored) {
                // The descriptor is already no longer usable.
            }
            descriptor = null;
        }
        if (pageBitmap != null) {
            pageBitmap.recycle();
            pageBitmap = null;
        }
        if (pageImage != null) pageImage.setImageDrawable(null);
        if (currentFile != null) {
            currentFile.delete();
            currentFile = null;
        }
        pageIndex = 0;
        updatePageControls();
    }
}
