package niu.patch.v5;
import java.lang.reflect.*;
import java.util.*;
import org.json.*;
import android.content.Context;
import java.io.File;

/** Read-only original app cache getters. No Bluetooth, HTTP, writes, or account-token export. */
public final class HardwareCache {
    public static String selectedSn() throws Exception {
        Class<?> c=Class.forName("com.niu.cloud.store.c");Object store=c.getMethod("v").invoke(null);
        String sn=(String)c.getMethod("A").invoke(store);
        if(sn==null||sn.isEmpty())throw new IllegalStateException("Kein gespeichertes Fahrzeug ausgewählt");return sn;
    }
    private static Object singleton(Class<?> type) throws Exception {
        for(Field field:type.getDeclaredFields())if(Modifier.isStatic(field.getModifiers())&&field.getType()==type){field.setAccessible(true);return field.get(null);}
        throw new IllegalStateException("Kein Speicher-Singleton");
    }
    public static String identityHash(String sn)throws Exception {
        StringBuilder out=new StringBuilder();for(byte b:java.security.MessageDigest.getInstance("SHA-256").digest(sn.getBytes("UTF-8")))out.append(String.format(Locale.ROOT,"%02x",b&255));return out.toString();
    }
    public static JSONObject inspect(Context app) throws Exception {
        String sn=selectedSn(); HardwareFields fields=new HardwareFields(); JSONArray sources=new JSONArray(); JSONObject generic=new JSONObject();
        Class<?> manager=Class.forName("com.niu.cloud.manager.n");
        Object vehicle=manager.getMethod("n1",String.class).invoke(manager.getMethod("L0").invoke(null),sn);
        if(vehicle==null)throw new IllegalStateException("Ausgewähltes Fahrzeug fehlt in angemeldeter Fahrzeugliste");
        for(String getter:new String[]{"getDevice_version","getSoft_version","getBMS_firmware_ver","getLastUpdateTime"})try{
            Object value=vehicle.getClass().getMethod(getter).invoke(vehicle);generic.put(getter,value);
        }catch(Exception ignored){}
        for(String table:new String[]{"com.niu.cloud.cache.a","com.niu.cloud.store.a","com.niu.cloud.store.c","com.niu.cloud.store.g"}) {
            JSONObject source=new JSONObject().put("reader",table).put("scope","only keys associated with selected vehicle");
            try {
                Class<?> type=Class.forName(table);Object store=singleton(type);
                // Explicit per-vehicle cached device info and status; do not export the complete objects.
                if(table.equals("com.niu.cloud.cache.a"))for(String getter:new String[]{"t","v"}) {
                    String json=(String)type.getMethod(getter,String.class).invoke(store,sn);
                    fields.scan(json,table+"."+getter+"(selected_vehicle)",sn);
                    source.put(getter+"_bytes",json==null?0:json.length());
                }
                String[] keys=(String[])type.getMethod("h").invoke(store);int selected=0;
                if(keys!=null)for(String key:keys)if(key.contains(sn)) {
                    selected++;
                    String value=(String)type.getMethod("getString",String.class,String.class).invoke(store,key,"");
                    fields.scanScopedKey(key,value,table+"["+key.replace(sn,"<selected_vehicle>")+"]",sn);
                }
                source.put("selected_vehicle_keys_scanned",selected);
            }catch(Exception error){source.put("read_error",error.getClass().getSimpleName());}
            sources.put(source);
        }
        try {
            Class<?> type=Class.forName("com.niu.cloud.cache.LocalDeviceInfo");Object companion=type.getField("Companion").get(null);
            Object info=companion.getClass().getMethod("l",String.class).invoke(companion,sn);
            if(info!=null) {
                String json=(String)type.getMethod("getCarDetailsJson").invoke(info);
                fields.scan(json,"LocalDeviceInfo.carDetailsJson(selected_vehicle)",sn);
                sources.put(new JSONObject().put("reader","LocalDeviceInfo.carDetailsJson").put("bytes",json==null?0:json.length()));
            }
        }catch(Exception error){sources.put(new JSONObject().put("reader","LocalDeviceInfo.carDetailsJson").put("read_error",error.getClass().getSimpleName()));}
        // Inspect existing MMKV tables, but read values only for the selected vehicle.
        // The original storage factory handles encryption; no keys or complete stores are exported.
        JSONObject mmkvReport=new JSONObject().put("reader","existing MMKV tables; selected-vehicle keys only");
        try {
            File directory=new File(app.getFilesDir(),"niu_mmkv_cache");File[] files=directory.listFiles();int tables=0,selected=0;
            Class<?> storage=Class.forName("com.niu.utils.storage.e");Object factory=storage.getField("a").get(null);
            if(files!=null)for(File file:files) {
                String table=file.getName();if(!file.isFile()||table.endsWith(".crc")||table.startsWith("."))continue;
                tables++;Object mmkv=storage.getMethod("p",String.class).invoke(factory,table);if(mmkv==null)continue;
                String[] keys=(String[])mmkv.getClass().getMethod("allKeys").invoke(mmkv);if(keys==null)continue;
                for(String key:keys)if(table.contains(sn)||key.contains(sn)) {
                    selected++;String value=(String)mmkv.getClass().getMethod("decodeString",String.class,String.class).invoke(mmkv,key,"");
                    fields.scanScopedKey(key,value,"MMKV#"+tables+"["+key.replace(sn,"<selected_vehicle>")+"]",sn);
                }
            }
            mmkvReport.put("existing_tables_inspected",tables).put("selected_vehicle_keys_scanned",selected);
        }catch(Exception error){mmkvReport.put("read_error",error.getClass().getSimpleName());}
        sources.put(mmkvReport);
        JSONObject observation=null;
        try {
            String saved=PatchState.archive().hardwareAudit();
            if(!saved.isEmpty())observation=fields.includeObservedSnapshot(new JSONObject(saved),identityHash(sn));
        }catch(Exception error){sources.put(new JSONObject().put("reader","saved original OTA observation").put("read_error",error.getClass().getSimpleName()));}
        JSONObject report=fields.result();report.put("format","niu-hardware-cache-audit-1");
        if(observation!=null)report.put("original_ota_observation",observation);
        report.put("source","original_app_local_cache_only");report.put("inspected_at_epoch_ms",System.currentTimeMillis());
        report.put("vehicle_sn_suffix",sn.substring(Math.max(0,sn.length()-4)));
        report.put("vehicle_sn_sha256",identityHash(sn));
        report.put("sources",sources);report.put("generic_vehicle_version_fields_not_used_as_component_hardware",generic);
        report.put("bluetooth_used",false);report.put("server_request_sent",false);
        report.put("scope_note","Capture app private storage and original read-only cache getters; not another Android package's private data or firmware files.");
        return report;
    }
    private HardwareCache(){}
}
