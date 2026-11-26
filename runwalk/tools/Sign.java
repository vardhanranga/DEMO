import com.android.apksig.ApkSigner;
import com.android.apksig.ApkVerifier;

import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.security.KeyStore;
import java.security.PrivateKey;
import java.security.cert.X509Certificate;
import java.util.Collections;

/**
 * Signs an APK with the v2 scheme (all a minSdk 24+ app needs) and verifies the result.
 * v1 (JAR) signing is off: apksig 2.3.0's v1 code does not run on current JDKs.
 * Usage: Sign keystore.p12 password alias in.apk out.apk
 */
public class Sign {
    public static void main(String[] args) throws Exception {
        File keystore = new File(args[0]);
        char[] password = args[1].toCharArray();
        String alias = args[2];
        File in = new File(args[3]);
        File out = new File(args[4]);

        KeyStore ks = KeyStore.getInstance("PKCS12");
        try (InputStream is = new FileInputStream(keystore)) {
            ks.load(is, password);
        }
        PrivateKey key = (PrivateKey) ks.getKey(alias, password);
        X509Certificate cert = (X509Certificate) ks.getCertificate(alias);

        ApkSigner.SignerConfig signer = new ApkSigner.SignerConfig.Builder(
                "RUNWALK", key, Collections.singletonList(cert)).build();
        new ApkSigner.Builder(Collections.singletonList(signer))
                .setInputApk(in)
                .setOutputApk(out)
                .setV1SigningEnabled(false)
                .setV2SigningEnabled(true)
                .build()
                .sign();

        ApkVerifier.Result result = new ApkVerifier.Builder(out).build().verify();
        for (ApkVerifier.IssueWithParams e : result.getErrors()) System.out.println("ERROR: " + e);
        for (ApkVerifier.IssueWithParams w : result.getWarnings()) System.out.println("WARNING: " + w);
        System.out.println("verified=" + result.isVerified()
                + " v1=" + result.isVerifiedUsingV1Scheme()
                + " v2=" + result.isVerifiedUsingV2Scheme());
        if (!result.isVerified()) System.exit(1);
    }
}
