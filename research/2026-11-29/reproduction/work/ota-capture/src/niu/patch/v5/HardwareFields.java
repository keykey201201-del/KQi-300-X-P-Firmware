package niu.patch.v5;
import java.util.*;
import org.json.*;

/** Extract only identified OTA fields; unrelated account and pairing data never leave the reader. */
public final class HardwareFields {
    private final JSONArray findings = new JSONArray();
    private final Map<String, LinkedHashSet<String>> values = new LinkedHashMap<>();
    private static final String[][] ALIASES = {
        {"foc_h_ver", "FOC", "hard_version"}, {"foc_hard_version", "FOC", "hard_version"},
        {"foc_hardware_version", "FOC", "hard_version"},
        {"foc_sn", "FOC", "ctrl_id"}, {"foc_serial_number", "FOC", "ctrl_id"}, {"foc_id", "FOC", "ctrl_id"},
        {"ecu_bt_h_ver", "ECU_BT", "hard_version"}, {"ble_hard_version", "ECU_BT", "hard_version"},
        {"ble_terminal_hard_version", "ECU_BT", "hard_version"},
        {"db_h_ver", "DB", "hard_version"}, {"db_hw_ver", "DB", "hard_version"}, {"db_hard_version", "DB", "hard_version"},
        {"bms_h_ver", "BMS", "hard_version"}, {"bms_hard_version", "BMS", "hard_version"},
        {"bms_bms_id", "BMS", "bms_id"},
        {"foc_s_ver", "FOC", "soft_version"}, {"foc_app_soft_version", "FOC", "soft_version"},
        {"ecu_bt_ver", "ECU_BT", "soft_version"}, {"ble_app_soft_version", "ECU_BT", "soft_version"},
        {"db_sw_ver", "DB", "soft_version"}, {"db_app_soft_version", "DB", "soft_version"},
        {"bms_s_ver", "BMS", "soft_version"}, {"bms_a_app_soft_version", "BMS", "soft_version"}
    };
    public void scan(String json, String source, String selectedSn) throws Exception {
        if (json == null || json.length() > 4*1024*1024) return;
        String text = json.trim();
        if (!(text.startsWith("{") || text.startsWith("["))) return;
        walk(new JSONTokener(text).nextValue(), source, selectedSn, "", 0);
    }
    public void scanScopedKey(String key,String value,String source,String selectedSn)throws Exception {
        for(String[] alias:ALIASES)if(key.equalsIgnoreCase(alias[0])||key.toLowerCase(Locale.ROOT).endsWith("_"+alias[0]))
            add(alias[1],alias[2],value==null?"":value.trim(),source);
        scan(value,source,selectedSn);
    }
    private void walk(Object value, String path, String selectedSn, String component, int depth) throws Exception {
        if (depth > 16 || findings.length() >= 250) return;
        if (value instanceof JSONObject) {
            JSONObject object = (JSONObject) value;
            // Never associate a cached record explicitly belonging to another vehicle.
            String sn = object.optString("sn", "");
            if (!sn.isEmpty() && !sn.equals(selectedSn)) return;
            String device = object.optString("devicetype", component);
            Iterator<String> keys = object.keys();
            while (keys.hasNext()) {
                String key = keys.next(); Object next = object.opt(key);
                if (next instanceof String || next instanceof Number) {
                    String text = String.valueOf(next).trim();
                    for (String[] alias : ALIASES) if (alias[0].equalsIgnoreCase(key)) add(alias[1], alias[2], text, path+"."+key);
                    if (Arrays.asList("FOC","DB","ECU_BT","BMS").contains(device) &&
                        Arrays.asList("hard_version","soft_version","ctrl_id","bms_id").contains(key)) add(device, key, text, path+"."+key);
                }
                if (next instanceof String && (((String) next).trim().startsWith("{") || ((String) next).trim().startsWith("["))) {
                    try { walk(new JSONTokener((String)next).nextValue(), path+"."+key, selectedSn, device, depth+1); } catch (JSONException ignored) { }
                } else if (next instanceof JSONObject || next instanceof JSONArray) walk(next, path+"."+key, selectedSn, device, depth+1);
            }
        } else if (value instanceof JSONArray) {
            JSONArray array=(JSONArray)value;
            for(int i=0;i<array.length();i++) walk(array.opt(i),path+"["+i+"]",selectedSn,component,depth+1);
        }
    }
    private void add(String type, String field, String value, String source) throws Exception {
        if (value.isEmpty() || value.equalsIgnoreCase("null") || value.length()>180) return;
        String key=type+"/"+field;
        LinkedHashSet<String> set=values.get(key);
        if(set==null){set=new LinkedHashSet<>();values.put(key,set);}set.add(value);
        findings.put(new JSONObject().put("devicetype",type).put("field",field).put("value",value).put("source",source));
    }
    public JSONObject result() throws Exception {
        JSONObject components=new JSONObject(); JSONArray conflicts=new JSONArray();
        for(Map.Entry<String,LinkedHashSet<String>> entry:values.entrySet()) {
            String[] key=entry.getKey().split("/");
            if(entry.getValue().size()!=1){conflicts.put(new JSONObject().put("field",entry.getKey()).put("values",new JSONArray(entry.getValue())));continue;}
            JSONObject component=components.optJSONObject(key[0]);if(component==null){component=new JSONObject();components.put(key[0],component);}
            component.put(key[1],entry.getValue().iterator().next());
        }
        JSONObject foc=components.optJSONObject("FOC");
        return new JSONObject().put("findings",findings).put("components",components).put("conflicts",conflicts)
            .put("usable_foc_hardware",foc!=null&&!foc.optString("hard_version","").isEmpty());
    }
    public JSONObject includeObservedSnapshot(JSONObject saved,String expectedHash)throws Exception {
        JSONObject observed=saved.optJSONObject("original_ota_observation");
        if(observed==null&&"observed_original_authenticated_ota_request".equals(saved.optString("source")))observed=saved;
        if(observed==null||!expectedHash.equals(observed.optString("vehicle_sn_sha256"))||!observed.optBoolean("usable_foc_hardware"))return null;
        JSONObject components=observed.getJSONObject("components");
        for(String type:new String[]{"ECU_BT","DB","FOC","BMS"}) {
            JSONObject component=components.optJSONObject(type);if(component==null)continue;
            JSONObject typed=new JSONObject(component.toString()).put("devicetype",type);
            scan(typed.toString(),"saved_original_ota_observation","");
        }
        return observed;
    }
}
