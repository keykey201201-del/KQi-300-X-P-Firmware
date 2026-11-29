package niu.patch.v5;
import org.json.*;
import java.io.*;
import java.nio.file.*;
import java.util.zip.*;
public final class HardwareTests {
    static int assertions;
    static void check(boolean ok,String message){assertions++;if(!ok)throw new AssertionError(message);}
    public static void main(String[] args)throws Exception {
        HardwareFields fields=new HardwareFields();
        fields.scan("{\"sn\":\"OWN\",\"foc_s_ver\":\"KBE38D03\",\"token\":\"SECRET\",\"soft_version\":\"GENERIC\"}","cache","OWN");
        check(!fields.result().getBoolean("usable_foc_hardware"),"Software cannot become hardware");
        fields.scan("{\"sn\":\"OTHER\",\"foc_h_ver\":\"WRONG\"}","foreign","OWN");
        check(!fields.result().getBoolean("usable_foc_hardware"),"Foreign vehicle excluded");
        fields.scan("{\"nested\":\"{\\\"foc_h_ver\\\":\\\"HW1\\\"}\",\"items\":[{\"devicetype\":\"BMS\",\"bms_id\":\"ID1\"}]}","nested","OWN");
        JSONObject result=fields.result();
        check(result.getBoolean("usable_foc_hardware"),"Nested encoded cache JSON inspected");
        check(result.getJSONObject("components").getJSONObject("FOC").getString("hard_version").equals("HW1"),"Hardware kept separate");
        check(result.getJSONObject("components").getJSONObject("BMS").getString("bms_id").equals("ID1"),"Typed component identifiers recognized");
        check(!result.toString().contains("SECRET")&&!result.toString().contains("GENERIC"),"Unrelated credentials and generic versions excluded");
        check(result.toString().contains("nested.nested.foc_h_ver"),"Field provenance preserved");
        fields.scanScopedKey("OWN_foc_h_ver","HW2","scalar","OWN");
        check(!fields.result().getBoolean("usable_foc_hardware"),"Conflicting hardware never selected");
        check(fields.result().getJSONArray("conflicts").length()==1,"Conflict reported");
        CaptureArchive archive=new CaptureArchive(Files.createTempDirectory("niu-hardware-audit-").toFile());
        archive.saveHardwareAudit(result.toString());
        check(archive.hardwareAudit().equals(result.toString()),"Audit persists exactly");
        check(archive.entries().length==0,"Hardware inspection is not a server response");
        ByteArrayOutputStream out=new ByteArrayOutputStream();archive.export(out);boolean found=false;
        try(ZipInputStream zip=new ZipInputStream(new ByteArrayInputStream(out.toByteArray()))){ZipEntry entry;while((entry=zip.getNextEntry())!=null)if(entry.getName().equals("hardware-cache-audit.json"))found=new String(zip.readAllBytes(),"UTF-8").equals(result.toString());}
        check(found,"Hardware audit exported exactly");
        PatchState.store=archive;
        String original="{\"sn\":\"OWN-VEHICLE-1234\",\"token\":\"SECRET\",\"devices\":[{\"devicetype\":\"FOC\",\"hard_version\":\"HW_REAL\",\"soft_version\":\"KBE13D03\"}]}";
        PatchHooks.beforePost("https://app-api-fk.niu.com/v5/ota/checkupdate",original);
        JSONObject observed=new JSONObject(archive.hardwareAudit());
        check(observed.getBoolean("usable_foc_hardware"),"Original request hardware observed");
        check(!observed.toString().contains("SECRET")&&!observed.toString().contains("OWN-VEHICLE-1234"),"Original request credentials and full serial excluded");
        check(observed.getJSONObject("components").getJSONObject("FOC").getString("hard_version").equals("HW_REAL"),"Original request hardware preserved");
        PatchHooks.probeContext("{\"source\":\"manual_test\"}");
        PatchHooks.beforePost("https://app-api-fk.niu.com/v5/ota/checkupdate",original.replace("HW_REAL","FAKE"));
        check(archive.hardwareAudit().equals(observed.toString(2)),"Manual context cannot overwrite captured hardware");
        PatchHooks.clearProbeContext();
        PatchHooks.beforePost("https://app-api-fk.niu.com/v5/user/profile",original);
        check(archive.hardwareAudit().equals(observed.toString(2)),"Unrelated requests not inspected");
        HardwareFields rescan=new HardwareFields();
        check(rescan.includeObservedSnapshot(observed,"wrong hash")==null&&!rescan.result().getBoolean("usable_foc_hardware"),"Foreign saved observation cannot be reused");
        check(rescan.includeObservedSnapshot(observed,observed.getString("vehicle_sn_sha256"))!=null&&rescan.result().getBoolean("usable_foc_hardware"),"Cache rescan retains real observed hardware");
        HardwareFields repeated=new HardwareFields();
        check(repeated.includeObservedSnapshot(new JSONObject().put("original_ota_observation",observed),observed.getString("vehicle_sn_sha256"))!=null,"Repeated cache rescans retain original provenance");
        System.out.println("PASS: "+assertions+" hardware cache assertions");
    }
}
