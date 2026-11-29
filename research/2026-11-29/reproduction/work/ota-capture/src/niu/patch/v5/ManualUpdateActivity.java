package niu.patch.v5;
import android.app.*;
import android.content.*;
import android.graphics.Color;
import android.os.Bundle;
import android.widget.*;
import java.io.*;
import java.text.SimpleDateFormat;
import java.util.*;

/** Capture-only UI. Contains no source override, download, or firmware-install action. */
public final class ManualUpdateActivity extends Activity {
    private TextView status;
    private Button probe;
    private Button older;
    private Button withHardware;
    private long lastProbeStarted;
    private static final int EXPORT = 731;
    private int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }
    @Override public void onCreate(Bundle saved) {
        super.onCreate(saved); PatchState.init(this);
        ScrollView scroll = new ScrollView(this);
        LinearLayout layout = new LinearLayout(this); layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(dp(20), dp(16), dp(20), dp(24)); layout.setBackgroundColor(Color.WHITE);
        scroll.addView(layout); setContentView(scroll);
        text(layout, "NIU OTA Capture", 27);
        text(layout, "Originale Serverantworten lokal speichern", 18);
        button(layout,"Gespeicherte Hardware prüfen",()->{
            try {
                String json=HardwareCache.inspect(this).toString(2);PatchState.archive().saveHardwareAudit(json);
                TextView content=new TextView(this);content.setText(json);content.setTextIsSelectable(true);content.setTextSize(12);content.setPadding(dp(12),dp(12),dp(12),dp(12));
                ScrollView report=new ScrollView(this);report.addView(content);
                new AlertDialog.Builder(this).setTitle("Lokale Hardwarediagnose").setView(report).setPositiveButton("Schließen",null).show();
            }catch(Exception error){status.setText("Hardwarediagnose fehlgeschlagen: "+error.getClass().getSimpleName()+": "+error.getMessage());}
        });
        text(layout, "Originale NIU-Serverantworten werden gespeichert; Updateangebote bleiben für die App gesperrt. Keine Firmwarequelle, kein Firmwaredownload, keine Installation.", 16);
        text(layout, "Ohne Bluetooth: gespeichertes, angemeldetes Fahrzeug und Screenshotversionen vom 24.11.2026 verwenden.\nBluetooth KBQ44V01 · Dashboard KBC38V05\nMotor KBE38D03 · Akku K3D35V13\nDie angebotene Zielversion KBE38D05 wird nicht als installierte Version gemeldet.", 15);
        probe = new Button(this); probe.setText("Serverabfrage ohne Bluetooth starten"); probe.setAllCaps(false);
        probe.setOnClickListener(v -> probe()); layout.addView(probe);
        older = new Button(this); older.setText("Ältere DE/EU/US-Version abfragen"); older.setAllCaps(false);
        older.setOnClickListener(v -> {
            String[] labels = new String[ScreenshotProbe.OLDER_PROFILES.length];
            for (int i = 0; i < labels.length; i++) {
                String[] row = ScreenshotProbe.OLDER_PROFILES[i];
                labels[i] = row[0] + " · " + row[1] + (i == 1 ? " · Nutzerbericht" : " · synthetischer Testwert");
            }
            new AlertDialog.Builder(this).setTitle("Eine einzelne Serverabfrage")
                .setItems(labels, (dialog, which) -> probe(which)).setNegativeButton("Abbrechen", null).show();
        }); layout.addView(older);
        withHardware=new Button(this);withHardware.setText("DE/EU/US mit gespeicherter Hardware");withHardware.setAllCaps(false);
        withHardware.setOnClickListener(v->{
            String[] labels=new String[ScreenshotProbe.OLDER_PROFILES.length];
            for(int i=0;i<labels.length;i++){String[] row=ScreenshotProbe.OLDER_PROFILES[i];labels[i]=row[0]+" · "+row[1]+" · gespeicherte Hardware";}
            new AlertDialog.Builder(this).setTitle("Eine Abfrage mit Hardwarecache").setItems(labels,(dialog,which)->probe(which,true)).setNegativeButton("Abbrechen",null).show();
        });layout.addView(withHardware);
        button(layout,"Erweiterte lesende OTA-Suche",()->{
            String[] labels=new String[ExpandedProbe.CASES.length];for(int i=0;i<labels.length;i++)labels[i]=i+" · "+ExpandedProbe.CASES[i][0];
            new AlertDialog.Builder(this).setTitle("Eine erweiterte Metadatenabfrage").setItems(labels,(dialog,which)->{
                long now=android.os.SystemClock.elapsedRealtime();if(lastProbeStarted!=0&&now-lastProbeStarted<15000){status.setText("Bitte 15 Sekunden Abstand halten.");return;}
                try{String label=ExpandedProbe.start(which);lastProbeStarted=now;status.setText("Lesende Metadatenabfrage gesendet: "+label+". Keine Firmwareübertragung.");}
                catch(Exception error){Throwable cause=error instanceof java.lang.reflect.InvocationTargetException?((java.lang.reflect.InvocationTargetException)error).getTargetException():error;status.setText("Nicht gestartet: "+cause.getClass().getSimpleName()+": "+cause.getMessage());}
            }).setNegativeButton("Abbrechen",null).show();
        });
        button(layout,"300P: Originalversionen abfragen",()->{
            String[] labels=new String[P300Probe.CASES.length];for(int i=0;i<labels.length;i++)labels[i]=i+" · "+P300Probe.CASES[i][0];
            new AlertDialog.Builder(this).setTitle("300P: eine reine Serverabfrage").setItems(labels,(dialog,which)->{
                long now=android.os.SystemClock.elapsedRealtime();if(lastProbeStarted!=0&&now-lastProbeStarted<15000){status.setText("Bitte 15 Sekunden Abstand halten.");return;}
                try{String label=P300Probe.start(which);lastProbeStarted=now;status.setText("300P-Metadatenabfrage gesendet: "+label+". Keine Änderung am Scooter.");}
                catch(Exception error){Throwable cause=error instanceof java.lang.reflect.InvocationTargetException?((java.lang.reflect.InvocationTargetException)error).getTargetException():error;status.setText("Nicht gestartet: "+cause.getClass().getSimpleName()+": "+cause.getMessage());}
            }).setNegativeButton("Abbrechen",null).show();
        });
        text(layout, "Testprofile melden nur eine andere MCU-Version. Sie verwenden dasselbe gespeicherte Fahrzeug. EU KBE01D02 stammt aus einem Nutzerbericht; die übrigen niedrigeren Versionen sind synthetische Testwerte. Zwischen Abfragen mindestens 15 Sekunden warten.", 14);
        text(layout, "Alternativ: mit dem Roller verbinden und dessen normale Firmwareprüfung öffnen. Antworten und Links hier ansehen oder als ZIP exportieren.", 15);
        status = text(layout, "", 15);
        button(layout, "Status aktualisieren", () -> refresh());
        button(layout, "Letzte originale Antwort ansehen", () -> show("Originale Antwort", "decoded-response.json"));
        button(layout, "Letzte Downloadlinks ansehen", () -> show("Downloadlinks", "download-links.txt"));
        button(layout, "Aufnahmen als ZIP speichern", () -> {
            if (PatchState.archive().entries().length == 0) { status.setText("Noch keine Aufnahme vorhanden."); return; }
            Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("application/zip");
            intent.putExtra(Intent.EXTRA_TITLE, "NIU_OTA_" + new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.ROOT).format(new Date()) + ".zip");
            startActivityForResult(intent, EXPORT);
        });
        text(layout, "ZIP enthält die HTTP-Antwort, die von NIU dekodierte Antwort und extrahierte Links. Auch Antworten ohne Update werden gespeichert. Der Capture-Code lädt keine Firmware herunter. Originale Antworten können Fahrzeugkennungen und signierte Links enthalten.", 15);
        button(layout, "Zurück zur NIU-App", () -> finish());
        refresh();
    }
    private TextView text(LinearLayout layout, String value, int size) {
        TextView view = new TextView(this); view.setText(value); view.setTextSize(size); view.setTextColor(Color.rgb(25, 35, 45));
        view.setPadding(0, dp(8), 0, dp(8)); layout.addView(view); return view;
    }
    private void button(LinearLayout layout, String label, Runnable run) {
        Button view = new Button(this); view.setText(label); view.setAllCaps(false);
        view.setOnClickListener(v -> run.run()); layout.addView(view);
    }
    private void refresh() { status.setText("Aufnahmen: " + PatchState.archive().entries().length + "\n" + PatchState.archive().status()); }
    private void probe() {
        probe(-1);
    }
    private void probe(int profile) {
        probe(profile,false);
    }
    private void probe(int profile,boolean useHardware) {
        long now = android.os.SystemClock.elapsedRealtime();
        if (lastProbeStarted != 0 && now - lastProbeStarted < 15000) {
            status.setText("Bitte 15 Sekunden Abstand zwischen Serverabfragen einhalten."); return;
        }
        final int before = PatchState.archive().entries().length;
        try {
            String vehicle = profile < 0 ? ScreenshotProbe.start() : ScreenshotProbe.startOlder(profile,useHardware);
            lastProbeStarted = now; probe.setEnabled(false); older.setEnabled(false);withHardware.setEnabled(false);
            String declared = profile < 0 ? "Screenshotversionen" : ScreenshotProbe.OLDER_PROFILES[profile][0] + " / " + ScreenshotProbe.OLDER_PROFILES[profile][1];
            status.setText("Serverabfrage gesendet: " + vehicle + "\n" + declared + "; ohne Bluetooth. Warte auf originale Antwort …");
            android.os.Handler handler = new android.os.Handler(android.os.Looper.getMainLooper());
            final long deadline = android.os.SystemClock.elapsedRealtime() + 35000;
            handler.postDelayed(new Runnable() {
                public void run() {
                    if (isFinishing() || isDestroyed()) return;
                    if (PatchState.archive().entries().length > before) { probe.setEnabled(true); older.setEnabled(true);withHardware.setEnabled(true); refresh(); return; }
                    if (android.os.SystemClock.elapsedRealtime() >= deadline) {
                        probe.setEnabled(true); older.setEnabled(true);withHardware.setEnabled(true); status.setText("Noch keine HTTP-Antwort erfasst.\n" + PatchState.archive().status()); return;
                    }
                    handler.postDelayed(this, 1000);
                }
            }, 1000);
        } catch (Exception error) {
            Throwable cause = error instanceof java.lang.reflect.InvocationTargetException ? ((java.lang.reflect.InvocationTargetException) error).getTargetException() : error;
            status.setText("Abfrage nicht gestartet: " + cause.getClass().getSimpleName() + ": " + cause.getMessage());
        }
    }
    @Override protected void onResume() { super.onResume(); if (status != null) refresh(); }
    private void show(String title, String file) {
        try {
            String value = PatchState.archive().latest(file);
            if (value.isEmpty()) value = "Noch keine Antwort bzw. keine Links vorhanden.";
            TextView text = new TextView(this); text.setText(value); text.setTextIsSelectable(true); text.setTextSize(13); text.setPadding(dp(16), dp(12), dp(16), dp(12));
            ScrollView scroll = new ScrollView(this); scroll.addView(text);
            new AlertDialog.Builder(this).setTitle(title).setView(scroll).setPositiveButton("Schließen", null).show();
        } catch (Exception error) { status.setText("Lesen fehlgeschlagen: " + error.getClass().getSimpleName()); }
    }
    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request != EXPORT || result != RESULT_OK || data == null || data.getData() == null) return;
        status.setText("ZIP wird gespeichert …");
        new Thread(() -> {
            try {
                OutputStream output = getContentResolver().openOutputStream(data.getData(), "w");
                if (output == null) throw new IOException("Kein Ausgabeziel");
                PatchState.archive().export(output);
                runOnUiThread(() -> status.setText("ZIP gespeichert.\n" + PatchState.archive().status()));
            } catch (Exception error) { runOnUiThread(() -> status.setText("Export fehlgeschlagen: " + error.getClass().getSimpleName())); }
        }, "NIU-OTA-export").start();
    }
}
