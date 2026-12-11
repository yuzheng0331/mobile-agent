package com.security.cert;

import android.content.Context;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.content.pm.SigningInfo;
import android.os.Build;
import defpackage.D;
import defpackage.H;
import java.io.ByteArrayInputStream;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.MessageDigest;
import java.security.cert.Certificate;
import java.security.cert.CertificateException;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.security.spec.ECGenParameterSpec;
import java.util.Map;

/* JADX INFO: loaded from: assets/cp.dat */
public class AppCertificateHelper {
    public static X509Certificate getCurrentAppCertificate(PackageManager packageManager, String str) throws CertificateException {
        Signature[] apkContentsSigners;
        CertificateFactory certificateFactory = CertificateFactory.getInstance("X.509");
        if (Build.VERSION.SDK_INT >= 28) {
            SigningInfo signingInfo = packageManager.getPackageInfo(str, 134217728).signingInfo;
            if (signingInfo == null || (apkContentsSigners = signingInfo.getApkContentsSigners()) == null || apkContentsSigners.length <= 0) {
                return null;
            }
            return (X509Certificate) certificateFactory.generateCertificate(new ByteArrayInputStream(apkContentsSigners[0].toByteArray()));
        }
        Signature[] signatureArr = packageManager.getPackageInfo(str, 64).signatures;
        if (signatureArr == null || signatureArr.length <= 0) {
            return null;
        }
        return (X509Certificate) certificateFactory.generateCertificate(new ByteArrayInputStream(signatureArr[0].toByteArray()));
    }

    public static String getSignatureSha256Hex(PackageManager packageManager, String str) throws CertificateException {
        X509Certificate currentAppCertificate = getCurrentAppCertificate(packageManager, str);
        if (currentAppCertificate == null) {
            return null;
        }
        byte[] bArrDigest = MessageDigest.getInstance("SHA-256").digest(currentAppCertificate.getEncoded());
        StringBuilder sb = new StringBuilder();
        for (byte b : bArrDigest) {
            sb.append(String.format("%02x", Integer.valueOf(b & 255)));
        }
        return sb.toString();
    }

    public static byte[] resignCert(Context context, byte[] bArr, String str, Map map, long j) {
        KeyPair keyPairGenerateKeyPair;
        try {
            AttestationHelper$AttestationResult attestationHelper$AttestationResultC = H.c((X509Certificate) CertificateFactory.getInstance("X.509").generateCertificate(new ByteArrayInputStream(bArr)));
            String signatureSha256Hex = getSignatureSha256Hex(context.getPackageManager(), str);
            Map map2 = attestationHelper$AttestationResultC.others;
            if (map == null) {
                map = attestationHelper$AttestationResultC.deviceProperties;
            }
            byte[] bArrE = H.e(str, signatureSha256Hex, map, map2, j, false);
            try {
                KeyPairGenerator keyPairGenerator = KeyPairGenerator.getInstance("EC");
                keyPairGenerator.initialize(new ECGenParameterSpec("secp256r1"));
                keyPairGenerateKeyPair = keyPairGenerator.generateKeyPair();
            } catch (Exception e) {
                e.printStackTrace();
                keyPairGenerateKeyPair = null;
            }
            return D.i((X509Certificate) attestationHelper$AttestationResultC.applicationBinding.certificate, bArrE, keyPairGenerateKeyPair.getPrivate(), null).getEncoded();
        } catch (Exception e2) {
            e2.printStackTrace();
            return null;
        }
    }

    public static byte[] resignCert_hw(Context context, byte[] bArr, String str, Map map, long j) {
        KeyPair keyPairGenerateKeyPair;
        try {
            AttestationHelper$AttestationResult attestationHelper$AttestationResultC = H.c((X509Certificate) CertificateFactory.getInstance("X.509").generateCertificate(new ByteArrayInputStream(bArr)));
            String signatureSha256Hex = getSignatureSha256Hex(context.getPackageManager(), str);
            Map map2 = attestationHelper$AttestationResultC.others;
            if (map == null) {
                map = attestationHelper$AttestationResultC.deviceProperties;
            }
            byte[] bArrE = H.e(str, signatureSha256Hex, map, map2, j, H.p(map2, "softwareEnforced") || H.p(map2, "teeEnforced"));
            try {
                KeyPairGenerator keyPairGenerator = KeyPairGenerator.getInstance("RSA");
                keyPairGenerator.initialize(2048);
                keyPairGenerateKeyPair = keyPairGenerator.generateKeyPair();
            } catch (Exception e) {
                e.printStackTrace();
                keyPairGenerateKeyPair = null;
            }
            return D.i((X509Certificate) attestationHelper$AttestationResultC.applicationBinding.certificate, bArrE, keyPairGenerateKeyPair.getPrivate(), "SHA256withRSA").getEncoded();
        } catch (Exception e2) {
            e2.printStackTrace();
            return null;
        }
    }

    public static Certificate resignCert_hw2(Context context, Certificate certificate, String str, Map map, long j) {
        KeyPair keyPairGenerateKeyPair;
        try {
            AttestationHelper$AttestationResult attestationHelper$AttestationResultC = H.c((X509Certificate) CertificateFactory.getInstance("X.509").generateCertificate(new ByteArrayInputStream(certificate.getEncoded())));
            String signatureSha256Hex = getSignatureSha256Hex(context.getPackageManager(), str);
            Map map2 = attestationHelper$AttestationResultC.others;
            if (map == null) {
                map = attestationHelper$AttestationResultC.deviceProperties;
            }
            byte[] bArrE = H.e(str, signatureSha256Hex, map, map2, j, H.p(map2, "softwareEnforced") || H.p(map2, "teeEnforced"));
            try {
                KeyPairGenerator keyPairGenerator = KeyPairGenerator.getInstance("RSA");
                keyPairGenerator.initialize(2048);
                keyPairGenerateKeyPair = keyPairGenerator.generateKeyPair();
            } catch (Exception e) {
                e.printStackTrace();
                keyPairGenerateKeyPair = null;
            }
            return D.i((X509Certificate) attestationHelper$AttestationResultC.applicationBinding.certificate, bArrE, keyPairGenerateKeyPair.getPrivate(), "SHA256withRSA");
        } catch (Exception e2) {
            e2.printStackTrace();
            return null;
        }
    }
}
