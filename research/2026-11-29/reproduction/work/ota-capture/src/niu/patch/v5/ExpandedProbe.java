package niu.patch.v5;
import java.util.*;
import java.lang.reflect.*;
import org.json.*;

/** Bounded metadata queries only. No Bluetooth APIs, download calls, update confirmations or commands. */
public final class ExpandedProbe {
    // label, endpoint, MCU software, hardware override (empty=observed), encryption, assignment
    public static final String[][] CASES={
      {"US · D00 · echte Hardware","checkupdate","KBE13D00","","2","ECU_BT,DB,FOC,BMS"},
      {"EU · D02 · passende EU-Hardware im HTTP-Test","checkupdate","KBE01D02","KBE01M02","2","ECU_BT,DB,FOC,BMS"},
      {"DE · D03 · passende DE-Hardware im HTTP-Test","checkupdate","KBE38D03","KBE38M02","2","ECU_BT,DB,FOC,BMS"},
      {"US · D00 · nur FOC · encryption 1","checkupdate","KBE13D00","","1","FOC"},
      {"EU · D00 · nur FOC · encryption 1","checkupdate","KBE01D00","KBE01M02","1","FOC"},
      {"DE · D00 · nur FOC · encryption 1","checkupdate","KBE38D00","KBE38M02","1","FOC"},
      {"US · leere Software · echte Hardware","checkupdate","","","2","FOC"},
      {"EU · leere Software · passende Hardware","checkupdate","","KBE01M02","2","FOC"},
      {"DE · leere Software · passende Hardware","checkupdate","","KBE38M02","2","FOC"},
      {"US · D00 · has_upgrade","has_upgrade","KBE13D00","","2","FOC"},
      {"EU · D00 · has_upgrade","has_upgrade","KBE01D00","KBE01M02","2","FOC"},
      {"DE · D00 · has_upgrade","has_upgrade","KBE38D00","KBE38M02","2","FOC"},
      {"Updateverlauf · 20 Einträge","logs","","","",""},
      {"OTA-Limitstatus lesen","limit","","","",""},
      {"Legacy-Check · US-Hardware","check","KBE13D00","","",""},
      {"Legacy-Check · DE-Hardware","check","KBE38D03","KBE38M02","",""}
    };
    public static String start(int index)throws Exception {
        if(index<0||index>=CASES.length)throw new IllegalArgumentException("Unbekanntes Profil");
        return send(index,CASES[index],"bounded_expanded_read_only_ota_search",index==2||index==15?"User screenshot and original DE software confirmation; regional hardware HTTP test":index==1?"Public owner report for EU software; regional hardware HTTP test":"Synthetic or empty version metadata test");
    }
    static String send(int index,String[] row,String source,String evidence)throws Exception {
        return send(index,row,source,evidence,true);
    }
    static String send(int index,String[] row,String source,String evidence,boolean includeVehicleSn)throws Exception {
        String path="v5/ota/"+row[1];
        if(!PatchHooks.isReadCapture(path))throw new IllegalStateException("Nicht lesender Endpunkt gesperrt");
        String sn=HardwareCache.selectedSn();JSONObject audit=new JSONObject(PatchState.archive().hardwareAudit());
        if(!HardwareCache.identityHash(sn).equals(audit.optString("vehicle_sn_sha256"))||!audit.optBoolean("usable_foc_hardware"))throw new IllegalStateException("Echte gespeicherte Hardware desselben Fahrzeugs erforderlich");
        JSONObject hardware=audit.getJSONObject("components");List<Map<String,Object>> devices=new ArrayList<>();JSONArray declared=new JSONArray();
        for(String type:new String[]{"ECU_BT","DB","FOC","BMS"}) {
            if(row[5].equals("FOC")&&!type.equals("FOC"))continue;
            JSONObject known=hardware.optJSONObject(type);if(known==null)known=new JSONObject();
            String soft=type.equals("FOC")?row[2]:known.optString("soft_version","");
            String hard=type.equals("FOC")&&!row[3].isEmpty()?row[3]:known.optString("hard_version","");
            Map<String,Object> device=new LinkedHashMap<>();device.put("devicetype",type);device.put("soft_version",soft);device.put("hard_version",hard);
            for(String key:new String[]{"ctrl_id","bms_id"})if(!known.optString(key,"").isEmpty())device.put(key,known.getString(key));
            devices.add(device);declared.put(new JSONObject(device));
        }
        Map<String,Object> params=new LinkedHashMap<>();if(includeVehicleSn)params.put("sn",sn);
        if(row[1].equals("logs")){params.put("pageindex",1);params.put("pagesize",20);}
        else if(row[1].equals("check")) {
            params.put("hardversion",row[3].isEmpty()?hardware.getJSONObject("FOC").getString("hard_version"):row[3]);params.put("softversion",row[2]);
        } else if(!row[1].equals("limit")) {
            params.put("devices",devices);if(!row[4].isEmpty())params.put("trans_encryption",row[4]);
            if(row[1].equals("checkupdate")&&!row[5].isEmpty())params.put("device_assign",row[5]);
        }
        JSONObject context=new JSONObject().put("source",source).put("test_index",index).put("test_label",row[0])
          .put("endpoint",path).put("vehicle_identity_changed",false).put("vehicle_sn_sha256",HardwareCache.identityHash(sn))
          .put("declared_versions",params.containsKey("devices")?declared:new JSONArray()).put("hardware_override_in_http_only",!row[3].isEmpty()).put("trans_encryption",row[4]).put("device_assign",row[5])
          .put("manually_declared_versions",true).put("version_evidence",evidence).put("bluetooth_used",false).put("scooter_write",false).put("firmware_transfer",false);
        context.put("vehicle_sn_included_in_http_query",includeVehicleSn);
        JSONObject publicParams=new JSONObject(params);publicParams.remove("sn");context.put("parameters_without_vehicle_sn",publicParams);
        Class<?> http=Class.forName("com.niu.cloud.utils.http.m"),parserBase=Class.forName("com.niu.cloud.utils.http.z"),callback=Class.forName("com.niu.cloud.utils.http.u");
        Object client=http.getMethod("F").invoke(null);
        Class<?> constants=Class.forName("e2.a");String base=(String)constants.getField("o").get(null);
        String url=(String)constants.getMethod("c0",String.class,String.class).invoke(null,base,path);
        Object parser=Class.forName("com.niu.cloud.utils.http.parser.f").getConstructor(Class.class).newInstance(org.json.JSONObject.class);
        Class<?> box=Class.forName("com.niu.cloud.utils.x0");
        Constructor<?> ctor=Class.forName("com.niu.cloud.manager.n$f").getDeclaredConstructor(callback,box,box,String.class);ctor.setAccessible(true);
        // This existing wrapper immediately returns when its downstream callback is null.
        Object noAction=ctor.newInstance(null,box.getConstructor().newInstance(),box.getConstructor().newInstance(),sn);
        PatchHooks.expectRead(path,context.toString());
        try {http.getMethod(row[1].equals("check")||row[1].equals("limit")?"D":"V",String.class,Map.class,parserBase,callback).invoke(client,url,params,parser,noAction);}
        finally{PatchHooks.clearProbeContext();}
        return row[0];
    }
    private ExpandedProbe(){}
}
