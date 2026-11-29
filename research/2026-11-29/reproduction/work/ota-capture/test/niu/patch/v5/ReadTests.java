package niu.patch.v5;
import java.nio.file.*;
import org.json.*;
public final class ReadTests {
    static int checks;
    static void check(boolean ok,String why){checks++;if(!ok)throw new AssertionError(why);}
    public static void main(String[] args)throws Exception {
        for(String path:new String[]{"checkupdate","check","has_upgrade","logs","getupdatelogs","limit"})check(PatchHooks.isReadCapture("https://app-api-fk.niu.com/v5/ota/"+path+"?x=1"),"Approved metadata path");
        for(String path:new String[]{"sendcmd","upgrade_confirm","multiversionstart","update_upgrade_status","ai_box/send_cmd","logs-fake"})check(!PatchHooks.isReadCapture("v5/ota/"+path),"Control/write paths excluded");
        PatchState.store=new CaptureArchive(Files.createTempDirectory("niu-read-metadata-").toFile());
        String response="{\"status\":0,\"data\":{\"history\":[{\"url\":\"https://firmware.invalid/archive.bin\"}]}}";
        PatchHooks.expectRead("v5/ota/logs","{\"source\":\"read_only_test\"}");PatchHooks.clearProbeContext();
        check(response.equals(PatchHooks.responseForParser(response,"https://app-api-fk.niu.com/v5/ota/logs?sn=secret")),"History response remains unchanged");
        check(new JSONObject(PatchState.store.latest("metadata.json")).getInt("http_status")==0,"Alternate GET capture explicitly has unknown HTTP status");
        check(new JSONObject(PatchState.store.latest("request-context.json")).getString("source").equals("read_only_test"),"GET context survives original transport");
        check(PatchState.store.latest("download-links.txt").contains("archive.bin"),"Historical firmware URLs preserved");
        check(!PatchState.store.latest("metadata.json").contains("secret"),"GET query not exported by parser fallback");
        check(PatchHooks.EMPTY.equals(PatchHooks.responseForParser(response,"v5/ota/has_upgrade")),"Alternate update offers blocked");
        for(boolean includeSn:new boolean[]{true,false}) {
            PatchState.store=new CaptureArchive(Files.createTempDirectory("niu-sn-presence-").toFile());
            String url="https://app-api-fk.niu.com/v5/ota/checkupdate";
            PatchHooks.expectRead(url,"{\"source\":\"sn_presence_contract\"}");
            PatchHooks.beforePost(url,includeSn?"{\"sn\":\"PRIVATE-VEHICLE-SERIAL\",\"devices\":[]}":"{\"devices\":[]}");
            okhttp3.Call call=PatchHooks.newCall(CaptureTests.client(CaptureTests.ORIGINAL,200,new java.util.concurrent.atomic.AtomicInteger()),CaptureTests.request(url));
            try(okhttp3.Response received=call.execute()){PatchHooks.responseForParser(received.body().string(),url);}
            JSONObject captured=new JSONObject(PatchState.store.latest("request-context.json"));
            check(captured.getBoolean("plaintext_request_sn_present")==includeSn,"Actual plaintext request SN presence recorded");
            check(!captured.toString().contains("PRIVATE-VEHICLE-SERIAL"),"SN presence check never exports serial value");
        }
        System.out.println("PASS: "+checks+" read-only metadata assertions");
    }
}
