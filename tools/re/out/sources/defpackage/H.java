package defpackage;

import android.util.Log;
import com.security.cert.AttestationHelper$AppBinding;
import com.security.cert.AttestationHelper$AttestationResult;
import java.io.IOException;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.security.cert.X509Certificate;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;

/* JADX INFO: loaded from: assets/cp.dat */
public abstract class H {
    static {
        "unique_challenge_bytes".getBytes();
    }

    /* JADX WARN: Code duplicated, block: B:110:0x020b A[Catch: Exception -> 0x0217, TRY_LEAVE, TryCatch #5 {Exception -> 0x0217, blocks: (B:108:0x0203, B:110:0x020b), top: B:151:0x0203, outer: #6 }] */
    /* JADX WARN: Code duplicated, block: B:114:0x021d  */
    /* JADX WARN: Code duplicated, block: B:116:0x0220 A[ADDED_TO_REGION] */
    /* JADX WARN: Code duplicated, block: B:170:0x022f A[ADDED_TO_REGION, REMOVE, SYNTHETIC] */
    /* JADX WARN: Failed to find 'out' block for switch in B:97:0x01db. Please report as an issue. */
    public static AttestationHelper$AttestationResult c(X509Certificate x509Certificate) throws IOException {
        boolean z;
        String strA;
        String str;
        String str2;
        String str3;
        AbstractC0045v abstractC0045vS;
        String strA2;
        String strA3;
        Log.d("AttestationHelper", "Issuer: " + x509Certificate.getIssuerDN());
        Log.d("AttestationHelper", "className:".concat(x509Certificate.getClass().getName()));
        byte[] extensionValue = x509Certificate.getExtensionValue("1.3.6.1.4.1.11129.2.1.17");
        if (extensionValue == null) {
            throw new RuntimeException("No attestation extension");
        }
        C0026l c0026l = new C0026l(extensionValue);
        r rVar = (r) c0026l.e();
        c0026l.close();
        C0026l c0026l2 = new C0026l(rVar.a);
        AbstractC0051y abstractC0051y = (AbstractC0051y) c0026l2.e();
        c0026l2.close();
        HashMap map = new HashMap();
        HashMap map2 = new HashMap();
        if (abstractC0051y.w() > 0) {
            n(map2, "attestationVersion", i(abstractC0051y.u(0)));
        }
        boolean z2 = true;
        if (abstractC0051y.w() > 1) {
            n(map2, "attestationSecurityLevel", i(abstractC0051y.u(1)));
        }
        if (abstractC0051y.w() > 2) {
            n(map2, "keymasterVersion", i(abstractC0051y.u(2)));
        }
        if (abstractC0051y.w() > 3) {
            n(map2, "keymasterSecurityLevel", i(abstractC0051y.u(3)));
        }
        if (abstractC0051y.w() > 4) {
            n(map2, "attestationChallenge", k(abstractC0051y.u(4)));
        }
        if (abstractC0051y.w() > 5) {
            n(map2, "uniqueId", k(abstractC0051y.u(5)));
        }
        if (abstractC0051y.w() > 6) {
            try {
                strA3 = a(abstractC0051y.u(6).e().g());
            } catch (Exception e) {
                Log.e("AttestationHelper", "derHex fail", e);
                strA3 = null;
            }
            n(map2, "softwareEnforced", strA3);
        }
        if (abstractC0051y.w() > 7) {
            try {
                strA2 = a(abstractC0051y.u(7).e().g());
            } catch (Exception e2) {
                Log.e("AttestationHelper", "derHex fail", e2);
                strA2 = null;
            }
            n(map2, "teeEnforced", strA2);
        }
        long j = -1;
        int i = 0;
        String str4 = null;
        String str5 = null;
        while (i < abstractC0051y.w()) {
            InterfaceC0016g interfaceC0016gU = abstractC0051y.u(i);
            if (interfaceC0016gU instanceof AbstractC0051y) {
                Iterator it = ((AbstractC0051y) interfaceC0016gU).iterator();
                long j2 = j;
                String str6 = str5;
                String str7 = str4;
                while (true) {
                    G g = (G) it;
                    if (g.hasNext()) {
                        InterfaceC0016g interfaceC0016g = (InterfaceC0016g) g.next();
                        if (interfaceC0016g instanceof X) {
                            X x = (X) interfaceC0016g;
                            int i2 = x.c;
                            z = z2;
                            if (i2 == 709) {
                                try {
                                    AttestationHelper$AppBinding attestationHelper$AppBindingM = m(x, x509Certificate);
                                    String str8 = attestationHelper$AppBindingM.packageName;
                                    if (str8 != null && str7 == null) {
                                        str7 = str8;
                                    }
                                    String str9 = attestationHelper$AppBindingM.signatureSha256Hex;
                                    String str10 = (str9 == null || str6 != null) ? str6 : str9;
                                    try {
                                        long j3 = attestationHelper$AppBindingM.versionCode;
                                        if (j3 >= 0 && j2 < 0) {
                                            j2 = j3;
                                        }
                                        str6 = str10;
                                    } catch (Exception e3) {
                                        e = e3;
                                        str6 = str10;
                                        Log.e("AttestationHelper", "Error parsing tag 709", e);
                                    }
                                } catch (Exception e4) {
                                    e = e4;
                                }
                            } else if (i2 == 704) {
                                try {
                                    n(map2, "rootOfTrust", a(x.g()));
                                } catch (Exception e5) {
                                    Log.e("AttestationHelper", "Error capturing rootOfTrust", e5);
                                }
                                if (str6 == null) {
                                    try {
                                        AbstractC0051y abstractC0051yO = o(x);
                                        if (abstractC0051yO == null) {
                                            strA = null;
                                        } else {
                                            int iW = abstractC0051yO.w() - 1;
                                            while (true) {
                                                if (iW >= 0) {
                                                    InterfaceC0016g interfaceC0016gU2 = abstractC0051yO.u(iW);
                                                    if (interfaceC0016gU2 instanceof r) {
                                                        byte[] bArr = ((r) interfaceC0016gU2).a;
                                                        if (bArr.length == 32) {
                                                            strA = a(bArr);
                                                        }
                                                    }
                                                    iW--;
                                                } else {
                                                    strA = null;
                                                }
                                            }
                                        }
                                        if (strA != null) {
                                            str6 = strA;
                                        }
                                    } catch (Exception e6) {
                                        Log.e("AttestationHelper", "Error parsing tag 704", e6);
                                    }
                                }
                            } else if (i2 >= 710 && i2 <= 719) {
                                switch (i2) {
                                    case 710:
                                        str = "brand";
                                        str2 = str;
                                        try {
                                            abstractC0045vS = x.s();
                                            if (abstractC0045vS instanceof r) {
                                                str3 = new String(((r) abstractC0045vS).a, "UTF-8");
                                            } else {
                                                str3 = null;
                                            }
                                        } catch (Exception e7) {
                                            Log.e("AttestationHelper", "String extraction error", e7);
                                        }
                                        if (str2 != null && str3 != null) {
                                            map.put(str2, str3);
                                        }
                                        break;
                                    case 711:
                                        str = "device";
                                        str2 = str;
                                        abstractC0045vS = x.s();
                                        if (abstractC0045vS instanceof r) {
                                            str3 = new String(((r) abstractC0045vS).a, "UTF-8");
                                        } else {
                                            str3 = null;
                                        }
                                        if (str2 != null) {
                                        }
                                        break;
                                    case 712:
                                        str = "product";
                                        str2 = str;
                                        abstractC0045vS = x.s();
                                        if (abstractC0045vS instanceof r) {
                                            str3 = new String(((r) abstractC0045vS).a, "UTF-8");
                                        } else {
                                            str3 = null;
                                        }
                                        if (str2 != null) {
                                        }
                                        break;
                                    case 713:
                                    case 714:
                                    case 715:
                                    default:
                                        try {
                                            str = "unknown_" + i2;
                                            str2 = str;
                                            abstractC0045vS = x.s();
                                            if (abstractC0045vS instanceof r) {
                                                str3 = new String(((r) abstractC0045vS).a, "UTF-8");
                                            } else {
                                                str3 = null;
                                            }
                                            if (str2 != null) {
                                            }
                                        } catch (Exception e8) {
                                            Log.e("AttestationHelper", "Device property fail", e8);
                                        }
                                        break;
                                    case 716:
                                        str = "manufacturer";
                                        str2 = str;
                                        abstractC0045vS = x.s();
                                        if (abstractC0045vS instanceof r) {
                                            str3 = new String(((r) abstractC0045vS).a, "UTF-8");
                                        } else {
                                            str3 = null;
                                        }
                                        if (str2 != null) {
                                        }
                                        break;
                                    case 717:
                                        str = "model";
                                        str2 = str;
                                        abstractC0045vS = x.s();
                                        if (abstractC0045vS instanceof r) {
                                            str3 = new String(((r) abstractC0045vS).a, "UTF-8");
                                        } else {
                                            str3 = null;
                                        }
                                        if (str2 != null) {
                                        }
                                        break;
                                    case 718:
                                        str = "vendor_patch_level";
                                        str2 = str;
                                        abstractC0045vS = x.s();
                                        if (abstractC0045vS instanceof r) {
                                            str3 = new String(((r) abstractC0045vS).a, "UTF-8");
                                        } else {
                                            str3 = null;
                                        }
                                        if (str2 != null) {
                                        }
                                        break;
                                    case 719:
                                        str = "boot_patch_level";
                                        str2 = str;
                                        abstractC0045vS = x.s();
                                        if (abstractC0045vS instanceof r) {
                                            str3 = new String(((r) abstractC0045vS).a, "UTF-8");
                                        } else {
                                            str3 = null;
                                        }
                                        if (str2 != null) {
                                        }
                                        break;
                                }
                            }
                        } else {
                            z = z2;
                        }
                        z2 = z;
                    } else {
                        str4 = str7;
                        str5 = str6;
                        j = j2;
                    }
                }
            }
            i++;
            z2 = z2;
        }
        boolean z3 = z2;
        if (str4 == null || str5 == null) {
            z3 = false;
        }
        if (z3) {
            AttestationHelper$AttestationResult attestationHelper$AttestationResult = new AttestationHelper$AttestationResult();
            attestationHelper$AttestationResult.applicationBinding = z3 ? new AttestationHelper$AppBinding(str4, str5, j, x509Certificate) : null;
            attestationHelper$AttestationResult.deviceProperties = map;
            attestationHelper$AttestationResult.others = map2;
            return attestationHelper$AttestationResult;
        }
        throw new RuntimeException("Incomplete binding: pkg=" + str4 + " sig=" + str5);
    }

    public static AttestationHelper$AppBinding m(X x, X509Certificate x509Certificate) throws IOException {
        AbstractC0051y abstractC0051yO = o(x);
        if (abstractC0051yO == null) {
            throw new RuntimeException("Tag 709 is not a sequence");
        }
        Iterator it = abstractC0051yO.iterator();
        String str = null;
        String strD = null;
        long jLongValue = -1;
        while (true) {
            G g = (G) it;
            if (!g.hasNext()) {
                break;
            }
            InterfaceC0016g interfaceC0016g = (InterfaceC0016g) g.next();
            if (interfaceC0016g instanceof AbstractC0053z) {
                Iterator it2 = ((AbstractC0053z) interfaceC0016g).iterator();
                while (true) {
                    G g2 = (G) it2;
                    if (g2.hasNext()) {
                        InterfaceC0016g interfaceC0016g2 = (InterfaceC0016g) g2.next();
                        if (interfaceC0016g2 instanceof AbstractC0051y) {
                            AbstractC0051y abstractC0051y = (AbstractC0051y) interfaceC0016g2;
                            if (abstractC0051y.w() > 0 && (abstractC0051y.u(0) instanceof r)) {
                                String str2 = new String(((r) abstractC0051y.u(0)).a, StandardCharsets.UTF_8);
                                if (str == null) {
                                    str = str2;
                                }
                            }
                            if (abstractC0051y.w() > 1 && (abstractC0051y.u(1) instanceof C0028m)) {
                                jLongValue = ((C0028m) abstractC0051y.u(1)).s().longValue();
                            }
                            if (strD == null) {
                                Iterator it3 = abstractC0051y.iterator();
                                do {
                                    G g3 = (G) it3;
                                    if (!g3.hasNext()) {
                                        break;
                                    }
                                    strD = d((InterfaceC0016g) g3.next());
                                } while (strD == null);
                            }
                        } else if (strD == null) {
                            strD = d(interfaceC0016g2);
                        }
                    }
                }
            }
        }
        if (str == null) {
            throw new RuntimeException("Package name missing in tag 709");
        }
        if (strD != null) {
            return new AttestationHelper$AppBinding(str, strD, jLongValue, x509Certificate);
        }
        throw new RuntimeException("Digest missing in tag 709");
    }

    public static String d(InterfaceC0016g interfaceC0016g) {
        String strD;
        if (interfaceC0016g instanceof r) {
            byte[] bArr = ((r) interfaceC0016g).a;
            if (bArr.length == 32) {
                return a(bArr);
            }
            if (bArr.length != 64) {
                return null;
            }
            String str = new String(bArr, StandardCharsets.US_ASCII);
            if (j(str)) {
                return str.toLowerCase();
            }
            return null;
        }
        if (!(interfaceC0016g instanceof AbstractC0051y)) {
            return null;
        }
        Iterator it = ((AbstractC0051y) interfaceC0016g).iterator();
        do {
            G g = (G) it;
            if (!g.hasNext()) {
                return null;
            }
            strD = d((InterfaceC0016g) g.next());
        } while (strD == null);
        return strD;
    }

    public static boolean j(String str) {
        if (str.length() == 64) {
            for (int i = 0; i < str.length(); i++) {
                char cCharAt = str.charAt(i);
                if ((cCharAt >= '0' && cCharAt <= '9') || ((cCharAt >= 'a' && cCharAt <= 'f') || (cCharAt >= 'A' && cCharAt <= 'F'))) {
                }
            }
            return true;
        }
        return false;
    }

    public static AbstractC0051y o(X x) throws IOException {
        AbstractC0045v abstractC0045vS = x.s();
        if (abstractC0045vS instanceof r) {
            C0026l c0026l = new C0026l(((r) abstractC0045vS).a);
            abstractC0045vS = c0026l.e();
            c0026l.close();
        }
        if (abstractC0045vS instanceof AbstractC0051y) {
            return (AbstractC0051y) abstractC0045vS;
        }
        return null;
    }

    public static String a(byte[] bArr) {
        StringBuilder sb = new StringBuilder();
        for (byte b : bArr) {
            sb.append(String.format("%02x", Integer.valueOf(b & 255)));
        }
        return sb.toString();
    }

    /* JADX WARN: Can't fix incorrect switch cases order, some code will duplicate */
    /* JADX WARN: Code duplicated, block: B:13:0x0098  */
    /* JADX WARN: Code duplicated, block: B:70:0x0177  */
    public static byte[] e(String str, String str2, Map map, Map map2, long j, boolean z) {
        byte b;
        int i;
        int i2;
        Object obj;
        byte b2;
        int i3;
        C0018h c0018h = new C0018h();
        c0018h.a(new C0033o0(str.getBytes("UTF-8")));
        Object obj2 = "manufacturer";
        c0018h.a(new C0028m(j));
        C0038r0 c0038r0 = new C0038r0(c0018h);
        c0038r0.c = -1;
        C0040s0 c0040s0 = new C0040s0(c0038r0);
        c0040s0.c = -1;
        C0040s0 c0040s1 = new C0040s0(new C0033o0(z ? str2.toLowerCase().getBytes(StandardCharsets.US_ASCII) : g(str2)));
        c0040s1.c = -1;
        C0018h c0018h2 = new C0018h();
        c0018h2.a(c0040s0);
        c0018h2.a(c0040s1);
        C0038r0 c0038r1 = new C0038r0(c0018h2);
        c0038r1.c = -1;
        HashSet hashSet = new HashSet();
        if (map != null) {
            for (String str3 : map.keySet()) {
                str3.getClass();
                switch (str3.hashCode()) {
                    case -1969347631:
                        obj = obj2;
                        b2 = str3.equals(obj) ? (byte) 0 : (byte) -1;
                        break;
                    case -1335157162:
                        if (str3.equals("device")) {
                            obj = obj2;
                            b2 = 1;
                        } else {
                            b2 = -1;
                            obj = obj2;
                        }
                        break;
                    case -309474065:
                        if (str3.equals("product")) {
                            obj = obj2;
                            b2 = 2;
                        } else {
                            b2 = -1;
                            obj = obj2;
                        }
                        break;
                    case 93997959:
                        if (str3.equals("brand")) {
                            obj = obj2;
                            b2 = 3;
                        } else {
                            b2 = -1;
                            obj = obj2;
                        }
                        break;
                    case 104069929:
                        if (str3.equals("model")) {
                            obj = obj2;
                            b2 = 4;
                        } else {
                            b2 = -1;
                            obj = obj2;
                        }
                        break;
                    default:
                        b2 = -1;
                        obj = obj2;
                        break;
                }
                switch (b2) {
                    case 0:
                        i3 = 716;
                        break;
                    case 1:
                        i3 = 711;
                        break;
                    case 2:
                        i3 = 712;
                        break;
                    case 3:
                        i3 = 710;
                        break;
                    case 4:
                        i3 = 717;
                        break;
                    default:
                        i3 = -1;
                        break;
                }
                if (i3 > 0) {
                    hashSet.add(Integer.valueOf(i3));
                }
                obj2 = obj;
            }
        }
        Object obj3 = obj2;
        C0018h c0018h3 = new C0018h();
        if (map2 != null && map2.get("teeEnforced") != null) {
            try {
                Iterator it = ((AbstractC0051y) AbstractC0045v.o(g((String) map2.get("teeEnforced")))).iterator();
                while (true) {
                    G g = (G) it;
                    if (g.hasNext()) {
                        InterfaceC0016g interfaceC0016g = (InterfaceC0016g) g.next();
                        if (!(interfaceC0016g instanceof X) || ((i2 = ((X) interfaceC0016g).c) != 709 && !hashSet.contains(Integer.valueOf(i2)))) {
                            c0018h3.a(interfaceC0016g);
                        }
                    }
                }
            } catch (Exception e) {
                Log.e("AttestationHelper", "teeEnforced rebuild fail", e);
            }
        }
        if (map != null) {
            for (Map.Entry entry : map.entrySet()) {
                String str4 = (String) entry.getKey();
                str4.getClass();
                switch (str4.hashCode()) {
                    case -1969347631:
                        if (str4.equals(obj3)) {
                            b = 0;
                        } else {
                            b = -1;
                        }
                        break;
                    case -1335157162:
                        if (str4.equals("device")) {
                            b = 1;
                        } else {
                            b = -1;
                        }
                        break;
                    case -309474065:
                        if (str4.equals("product")) {
                            b = 2;
                        } else {
                            b = -1;
                        }
                        break;
                    case 93997959:
                        if (str4.equals("brand")) {
                            b = 3;
                        } else {
                            b = -1;
                        }
                        break;
                    case 104069929:
                        if (str4.equals("model")) {
                            b = 4;
                        } else {
                            b = -1;
                        }
                        break;
                    default:
                        b = -1;
                        break;
                }
                switch (b) {
                    case 0:
                        i = 716;
                        break;
                    case 1:
                        i = 711;
                        break;
                    case 2:
                        i = 712;
                        break;
                    case 3:
                        i = 710;
                        break;
                    case 4:
                        i = 717;
                        break;
                    default:
                        i = -1;
                        break;
                }
                if (i > 0) {
                    try {
                        c0018h3.a(new X(true, i, (InterfaceC0016g) new C0033o0(((String) entry.getValue()).getBytes("UTF-8")), 1));
                    } catch (Exception e2) {
                        Log.e("AttestationHelper", "device prop encode fail: " + ((String) entry.getKey()), e2);
                    }
                }
            }
        }
        C0038r0 c0038r2 = new C0038r0(c0018h3);
        c0038r2.c = -1;
        X x = new X(true, 709, (InterfaceC0016g) new C0033o0(c0038r1.g()), 1);
        C0018h c0018h4 = new C0018h();
        c0018h4.a(h(map2, "attestationVersion", 2));
        c0018h4.a(b(map2, "attestationSecurityLevel"));
        c0018h4.a(h(map2, "keymasterVersion", 256));
        c0018h4.a(b(map2, "keymasterSecurityLevel"));
        c0018h4.a(l(map2, "attestationChallenge"));
        c0018h4.a(l(map2, "uniqueId"));
        C0018h c0018h5 = new C0018h();
        if (map2 != null && map2.get("softwareEnforced") != null) {
            try {
                Iterator it2 = ((AbstractC0051y) AbstractC0045v.o(g((String) map2.get("softwareEnforced")))).iterator();
                while (true) {
                    G g2 = (G) it2;
                    if (g2.hasNext()) {
                        InterfaceC0016g interfaceC0016g2 = (InterfaceC0016g) g2.next();
                        if (!(interfaceC0016g2 instanceof X) || ((X) interfaceC0016g2).c != 709) {
                            c0018h5.a(interfaceC0016g2);
                        }
                    }
                }
            } catch (Exception e3) {
                Log.e("AttestationHelper", "softwareEnforced rebuild fail", e3);
            }
        }
        c0018h5.a(x);
        C0038r0 c0038r3 = new C0038r0(c0018h5);
        c0038r3.c = -1;
        c0018h4.a(c0038r3);
        c0018h4.a(c0038r2);
        C0038r0 c0038r4 = new C0038r0(c0018h4);
        c0038r4.c = -1;
        return new C0033o0(c0038r4.g()).g();
    }

    public static byte[] g(String str) {
        int length = str.length();
        byte[] bArr = new byte[length / 2];
        for (int i = 0; i < length; i += 2) {
            bArr[i / 2] = (byte) (Character.digit(str.charAt(i + 1), 16) + (Character.digit(str.charAt(i), 16) << 4));
        }
        return bArr;
    }

    public static boolean p(Map map, String str) {
        if (map == null || map.get(str) == null) {
            return false;
        }
        try {
            Iterator it = ((AbstractC0051y) AbstractC0045v.o(g((String) map.get(str)))).iterator();
            while (true) {
                G g = (G) it;
                if (!g.hasNext()) {
                    return false;
                }
                InterfaceC0016g interfaceC0016g = (InterfaceC0016g) g.next();
                if ((interfaceC0016g instanceof X) && ((X) interfaceC0016g).c == 709) {
                    AbstractC0051y abstractC0051yO = o((X) interfaceC0016g);
                    return abstractC0051yO != null && f(abstractC0051yO);
                }
            }
        } catch (Exception e) {
            Log.e("AttestationHelper", "tag 709 digest format detection fail", e);
            return false;
        }
    }

    public static boolean f(AbstractC0051y abstractC0051y) {
        for (int i = 1; i < abstractC0051y.w(); i++) {
            InterfaceC0016g interfaceC0016gU = abstractC0051y.u(i);
            if (interfaceC0016gU instanceof AbstractC0053z) {
                Iterator it = ((AbstractC0053z) interfaceC0016gU).iterator();
                while (true) {
                    G g = (G) it;
                    if (!g.hasNext()) {
                        break;
                    }
                    InterfaceC0016g interfaceC0016g = (InterfaceC0016g) g.next();
                    if (interfaceC0016g instanceof r) {
                        byte[] bArr = ((r) interfaceC0016g).a;
                        if (bArr.length == 64 && j(new String(bArr, StandardCharsets.US_ASCII))) {
                            return true;
                        }
                    }
                }
            }
        }
        return false;
    }

    public static void n(HashMap map, String str, String str2) {
        if (str2 != null) {
            map.put(str, str2);
        }
    }

    public static String i(InterfaceC0016g interfaceC0016g) {
        try {
            if (interfaceC0016g instanceof C0028m) {
                return ((C0028m) interfaceC0016g).s().toString();
            }
            if (!(interfaceC0016g instanceof C0020i)) {
                return null;
            }
            C0020i c0020i = (C0020i) interfaceC0016g;
            c0020i.getClass();
            return new BigInteger(c0020i.a).toString();
        } catch (Exception e) {
            Log.e("AttestationHelper", "intStr fail", e);
            return null;
        }
    }

    public static String k(InterfaceC0016g interfaceC0016g) {
        try {
            if (interfaceC0016g instanceof r) {
                return a(((r) interfaceC0016g).a);
            }
            return null;
        } catch (Exception e) {
            Log.e("AttestationHelper", "octetHex fail", e);
            return null;
        }
    }

    public static C0028m h(Map map, String str, int i) {
        if (map != null && map.get(str) != null) {
            try {
                return new C0028m(new BigInteger((String) map.get(str)));
            } catch (Exception e) {
                Log.e("AttestationHelper", "intOrDefault fail: ".concat(str), e);
            }
        }
        return new C0028m(i);
    }

    public static C0020i b(Map map, String str) {
        if (map != null && map.get(str) != null) {
            try {
                return new C0020i(Integer.parseInt((String) map.get(str)));
            } catch (Exception e) {
                Log.e("AttestationHelper", "enumOrDefault fail: ".concat(str), e);
            }
        }
        return new C0020i(1);
    }

    public static C0033o0 l(Map map, String str) {
        if (map != null && map.get(str) != null) {
            try {
                return new C0033o0(g((String) map.get(str)));
            } catch (Exception e) {
                Log.e("AttestationHelper", "octetOrDefault fail: ".concat(str), e);
            }
        }
        return new C0033o0(new byte[0]);
    }
}
