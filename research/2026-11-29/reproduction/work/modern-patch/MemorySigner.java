import java.io.*;
import java.nio.*;
import java.nio.file.*;
import java.security.*;
import java.security.cert.*;
import java.util.*;
import com.android.apksig.ApkSigner;
import com.android.apksig.util.*;

/** Avoids a second on-disk APK by signing the stdin archive in memory. */
public class MemorySigner {
    public static void main(String[] args) throws Exception {
        byte[] input = System.in.readAllBytes();
        char[] password = Files.readString(Path.of(args[1])).trim().toCharArray();
        KeyStore store = KeyStore.getInstance("PKCS12");
        try (InputStream in = Files.newInputStream(Path.of(args[0]))) { store.load(in, password); }
        String alias = store.aliases().nextElement();
        PrivateKey key = (PrivateKey) store.getKey(alias, password);
        List<X509Certificate> chain = new ArrayList<>();
        for (java.security.cert.Certificate c : store.getCertificateChain(alias)) chain.add((X509Certificate)c);
        Arrays.fill(password, '\0');
        ApkSigner.SignerConfig signer = new ApkSigner.SignerConfig.Builder("niu-patch", key, chain).build();
        ReadableDataSink output = DataSinks.newInMemoryDataSink(input.length + 65536);
        new ApkSigner.Builder(Collections.singletonList(signer))
            .setInputApk(DataSources.asDataSource(ByteBuffer.wrap(input))).setOutputApk(output)
            .setMinSdkVersion(26).setV1SigningEnabled(true).setV2SigningEnabled(true)
            .setV3SigningEnabled(true).setV4SigningEnabled(false).build().sign();
        try (OutputStream file = Files.newOutputStream(Path.of(args[2]))) {
            output.feed(0, output.size(), DataSinks.asDataSink(file));
        }
        System.out.println("Signed APK written: " + output.size() + " bytes");
    }
}
