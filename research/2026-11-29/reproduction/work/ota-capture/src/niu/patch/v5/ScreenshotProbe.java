package niu.patch.v5;
import java.lang.reflect.*;
import java.util.*;
import org.json.*;

/** A single read-only check through NIU's existing authenticated HTTP path. */
public final class ScreenshotProbe {
    public static final String[][] VERSIONS = {
        {"ECU_BT", "KBQ44V01"}, {"DB", "KBC38V05"}, {"FOC", "KBE38D03"}, {"BMS", "K3D35V13"}
    };
    public static final String[][] OLDER_PROFILES = {
        {"DE", "KBE38D02", "synthetic_lower_version; release existence not verified"},
        {"EU", "KBE01D02", "public owner report: https://www.jupoma.de/niu-kqi-300x-tuning-us-mode/ (2026-08-03)"},
        {"US", "KBE13D02", "synthetic_lower_version; release existence not verified"},
        {"DE", "KBE38D01", "synthetic_lower_version; release existence not verified"},
        {"EU", "KBE01D01", "synthetic_lower_version; release existence not verified"},
        {"US", "KBE13D01", "synthetic_lower_version; release existence not verified"}
    };
    public static String start() throws Exception {
        return send(VERSIONS, "manual_server_check_with_user_screenshot_versions", "DE", "user screenshot 2026-11-24",false);
    }
    public static String startOlder(int index) throws Exception {
        return startOlder(index,false);
    }
    public static String startOlder(int index,boolean useHardware) throws Exception {
        if (index < 0 || index >= OLDER_PROFILES.length) throw new IllegalArgumentException("Unbekanntes Testprofil");
        String[] profile = OLDER_PROFILES[index];
        String[][] versions = new String[VERSIONS.length][2];
        for (int i = 0; i < versions.length; i++) versions[i] = VERSIONS[i].clone();
        versions[2][1] = profile[1];
        return send(versions, useHardware?"manual_older_mcu_version_test_with_cached_hardware":"manual_older_mcu_version_test", profile[0], profile[2],useHardware);
    }
    private static String send(String[][] declared, String source, String region, String evidence,boolean useHardware) throws Exception {
        Class<?> storedClass = Class.forName("com.niu.cloud.store.c");
        Object stored = storedClass.getMethod("v").invoke(null);
        String sn = (String) storedClass.getMethod("A").invoke(stored);
        if (sn == null || sn.trim().isEmpty()) throw new IllegalStateException("Kein gespeichertes Fahrzeug ausgewählt. Zuerst das eigene Fahrzeug in der NIU-App öffnen.");
        Class<?> managerClass = Class.forName("com.niu.cloud.manager.n");
        Object manager = managerClass.getMethod("L0").invoke(null);
        Object vehicle = managerClass.getMethod("n1", String.class).invoke(manager, sn);
        if (vehicle == null) throw new IllegalStateException("Das ausgewählte Fahrzeug ist nicht in der angemeldeten Fahrzeugliste.");
        String name = String.valueOf(vehicle.getClass().getMethod("getDeviceVisibleName").invoke(vehicle));
        String product = String.valueOf(vehicle.getClass().getMethod("getProductType").invoke(vehicle));
        String suffix = sn.substring(Math.max(0, sn.length()-4));
        Class<?> component = Class.forName("com.niu.cloud.modules.ota.bean.OtaDeviceType");
        JSONObject audit=null,hardware=new JSONObject();
        if(useHardware) {
            String saved=PatchState.archive().hardwareAudit();
            if(saved.isEmpty())throw new IllegalStateException("Zuerst gespeicherte Hardware prüfen");
            audit=new JSONObject(saved);
            if(!HardwareCache.identityHash(sn).equals(audit.optString("vehicle_sn_sha256")))throw new IllegalStateException("Hardwarediagnose gehört zu einem anderen Fahrzeug");
            if(!audit.optBoolean("usable_foc_hardware"))throw new IllegalStateException("Keine eindeutige gespeicherte MCU-Hardwareversion gefunden. Es wird keine identische Leerwert-Abfrage gesendet.");
            hardware=audit.getJSONObject("components");
        }
        List<Object> devices = new ArrayList<>(); JSONArray versions = new JSONArray();
        for (String[] row : declared) {
            JSONObject fields=hardware.optJSONObject(row[0]);if(fields==null)fields=new JSONObject();
            Object device=component.getConstructor(String.class, String.class,String.class).newInstance(row[0], row[1],fields.optString("hard_version",""));
            for(String key:new String[]{"ctrl_id","bms_id"})if(!fields.optString(key,"").isEmpty())component.getField(key).set(device,fields.getString(key));
            devices.add(device);
            versions.put(new JSONObject((Map<?,?>)component.getMethod("toMap").invoke(device)));
        }
        JSONObject context = new JSONObject();
        context.put("source", source);
        context.put("declared_mcu_region", region);
        context.put("mcu_version_evidence", evidence);
        context.put("vehicle_identity_changed", false);
        context.put("screenshot_date", "2026-11-24");
        context.put("vehicle_identity_source", "selected_bound_vehicle_from_original_niu_app_cache");
        context.put("vehicle_name", name); context.put("product_type", product);
        context.put("vehicle_sn_suffix", suffix);
        context.put("declared_versions", versions);
        context.put("versions_read_from_bluetooth", false);
        context.put("hardware_versions_known", useHardware);
        if(useHardware) {
            context.put("hardware_source",audit.optString("source","original_app_local_cache_only"));
            context.put("hardware_audit_epoch_ms",audit.getLong("inspected_at_epoch_ms"));
            context.put("hardware_scope","stored snapshot for the same vehicle; this manual HTTP query does not read or write Bluetooth");
        }
        context.put("bluetooth_used", false);
        context.put("requested_operation", "v5/ota/checkupdate only; no download or install");
        Class<?> callback = Class.forName("com.niu.cloud.utils.http.u");
        PatchHooks.probeContext(context.toString());
        try {
            managerClass.getMethod("d2", String.class, List.class, String.class, String.class, callback)
                .invoke(null, sn, devices, "2", "ECU_BT,DB,FOC,BMS", null);
        } finally { PatchHooks.clearProbeContext(); }
        return name + " · S/N …" + suffix;
    }
    private ScreenshotProbe() { }
}
