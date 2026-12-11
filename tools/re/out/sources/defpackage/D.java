package defpackage;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigInteger;
import java.security.GeneralSecurityException;
import java.security.NoSuchProviderException;
import java.security.PrivateKey;
import java.security.Signature;
import java.security.SignatureException;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.util.Date;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.Vector;

/* JADX INFO: loaded from: assets/cp.dat */
public abstract class D {
    public static void a(StringBuffer stringBuffer, I i, Hashtable hashtable) {
        String str = (String) hashtable.get(i.a);
        if (str == null) {
            str = i.a.a;
        }
        stringBuffer.append(str);
        stringBuffer.append('=');
        stringBuffer.append(j(i.b));
    }

    public static boolean b(B1 b1, B1 b2) {
        o1[] o1VarArr = (o1[]) b1.d.clone();
        o1[] o1VarArr2 = (o1[]) b2.d.clone();
        if (o1VarArr.length == o1VarArr2.length) {
            boolean z = (o1VarArr[0].i() == null || o1VarArr2[0].i() == null) ? false : !o1VarArr[0].i().a.n(o1VarArr2[0].i().a);
            for (int i = 0; i != o1VarArr.length; i++) {
                o1 o1Var = o1VarArr[i];
                if (z) {
                    for (int length = o1VarArr2.length - 1; length >= 0; length--) {
                        o1 o1Var2 = o1VarArr2[length];
                        if (o1Var2 != null && g(o1Var, o1Var2)) {
                            o1VarArr2[length] = null;
                        }
                    }
                } else {
                    for (int i2 = 0; i2 != o1VarArr2.length; i2++) {
                        o1 o1Var3 = o1VarArr2[i2];
                        if (o1Var3 != null && g(o1Var, o1Var3)) {
                            o1VarArr2[i2] = null;
                        }
                    }
                }
            }
            return true;
        }
        return false;
    }

    public static String c(InterfaceC0016g interfaceC0016g) {
        int i = 1;
        String strJ = j(interfaceC0016g);
        if (strJ.length() > 0 && strJ.charAt(0) == '#') {
            try {
                try {
                    InterfaceC0016g interfaceC0016gO = AbstractC0045v.o(T0.a.b(strJ, strJ.length() - 1));
                    if (interfaceC0016gO instanceof B) {
                        strJ = ((B) interfaceC0016gO).a();
                    }
                } catch (Exception e) {
                    C0043u c0043u = new C0043u("exception decoding Hex string: " + e.getMessage(), i);
                    c0043u.b = e;
                    throw c0043u;
                }
            } catch (IOException e2) {
                throw new IllegalStateException("unknown encoding in name: " + e2);
            }
        }
        int i2 = u1.a;
        char[] charArray = strJ.toCharArray();
        boolean z = false;
        for (int i3 = 0; i3 != charArray.length; i3++) {
            char c = charArray[i3];
            if ('A' <= c && 'Z' >= c) {
                charArray[i3] = (char) (c + ' ');
                z = true;
            }
        }
        if (z) {
            strJ = new String(charArray);
        }
        int length = strJ.length();
        if (length < 2) {
            return strJ;
        }
        int i4 = length - 1;
        int i5 = 0;
        while (i5 < i4 && strJ.charAt(i5) == '\\' && strJ.charAt(i5 + 1) == ' ') {
            i5 += 2;
        }
        int i6 = i5 + 1;
        int i7 = i4;
        while (i7 > i6 && strJ.charAt(i7 - 1) == '\\' && strJ.charAt(i7) == ' ') {
            i7 -= 2;
        }
        if (i5 > 0 || i7 < i4) {
            strJ = strJ.substring(i5, i7 + 1);
        }
        if (strJ.indexOf("  ") < 0) {
            return strJ;
        }
        StringBuffer stringBuffer = new StringBuffer();
        char cCharAt = strJ.charAt(0);
        stringBuffer.append(cCharAt);
        for (int i8 = 1; i8 < strJ.length(); i8++) {
            char cCharAt2 = strJ.charAt(i8);
            if (cCharAt != ' ' || cCharAt2 != ' ') {
                stringBuffer.append(cCharAt2);
                cCharAt = cCharAt2;
            }
        }
        return stringBuffer.toString();
    }

    public static byte[] d(byte[] bArr) {
        if (bArr == null) {
            return null;
        }
        return (byte[]) bArr.clone();
    }

    public static String e(int i, int i2) {
        StringBuilder sb;
        if (i == 64) {
            sb = new StringBuilder("[APPLICATION ");
        } else if (i != 128) {
            sb = i != 192 ? new StringBuilder("[UNIVERSAL ") : new StringBuilder("[PRIVATE ");
        } else {
            sb = new StringBuilder("[CONTEXT ");
        }
        sb.append(i2);
        sb.append("]");
        return sb.toString();
    }

    public static int f(byte[] bArr) {
        if (bArr == null) {
            return 0;
        }
        int length = bArr.length;
        int i = length + 1;
        while (true) {
            length--;
            if (length < 0) {
                return i;
            }
            i = (i * 257) ^ bArr[length];
        }
    }

    public static boolean g(o1 o1Var, o1 o1Var2) {
        if (o1Var.a.a.length == o1Var2.a.a.length) {
            I[] iArrJ = o1Var.j();
            I[] iArrJ2 = o1Var2.j();
            if (iArrJ.length == iArrJ2.length) {
                for (int i = 0; i != iArrJ.length; i++) {
                    I i2 = iArrJ[i];
                    I i3 = iArrJ2[i];
                    if (i2 == i3 || (i2 != null && i3 != null && i2.a.n(i3.a) && c(i2.b).equals(c(i3.b)))) {
                    }
                }
                return true;
            }
        }
        return false;
    }

    public static int h(InputStream inputStream, byte[] bArr, int i) throws IOException {
        int i2 = 0;
        while (i2 < i) {
            int i3 = inputStream.read(bArr, i2, i - i2);
            if (i3 < 0) {
                break;
            }
            i2 += i3;
        }
        return i2;
    }

    public static String j(InterfaceC0016g interfaceC0016g) {
        StringBuffer stringBuffer = new StringBuffer();
        if (!(interfaceC0016g instanceof B) || (interfaceC0016g instanceof C0048w0)) {
            try {
                stringBuffer.append('#');
                byte[] bArrH = interfaceC0016g.e().h();
                U0 u0 = T0.a;
                stringBuffer.append(u1.a(T0.a(bArrH, bArrH.length)));
            } catch (IOException unused) {
                throw new IllegalArgumentException("Other value has no encoded form");
            }
        } else {
            String strA = ((B) interfaceC0016g).a();
            if (strA.length() > 0 && strA.charAt(0) == '#') {
                stringBuffer.append('\\');
            }
            stringBuffer.append(strA);
        }
        int length = stringBuffer.length();
        int i = (stringBuffer.length() >= 2 && stringBuffer.charAt(0) == '\\' && stringBuffer.charAt(1) == '#') ? 2 : 0;
        while (i != length) {
            char cCharAt = stringBuffer.charAt(i);
            if (cCharAt != '\"' && cCharAt != '\\' && cCharAt != '+' && cCharAt != ',') {
                switch (cCharAt) {
                    case ';':
                    case '<':
                    case '=':
                    case '>':
                        break;
                    default:
                        i++;
                        break;
                }
            }
            stringBuffer.insert(i, "\\");
            i += 2;
            length++;
        }
        if (stringBuffer.length() > 0) {
            for (int i2 = 0; stringBuffer.length() > i2 && stringBuffer.charAt(i2) == ' '; i2 += 2) {
                stringBuffer.insert(i2, "\\");
            }
        }
        for (int length2 = stringBuffer.length() - 1; length2 >= 0 && stringBuffer.charAt(length2) == ' '; length2--) {
            stringBuffer.insert(length2, '\\');
        }
        return stringBuffer.toString();
    }

    public static X509Certificate i(X509Certificate x509Certificate, byte[] bArr, PrivateKey privateKey, String str) throws C0002a1, Z0, j1 {
        boolean z;
        E e;
        C0004b0 c0004b0I = C0004b0.i(x509Certificate.getEncoded());
        w1 w1Var = c0004b0I.b;
        P0 p0 = w1Var.l;
        B1 b1I = B1.i(w1Var.e);
        v1 v1VarI = v1.i(x509Certificate.getPublicKey().getEncoded());
        BigInteger bigIntegerS = c0004b0I.b.c.s();
        Date notBefore = x509Certificate.getNotBefore();
        Date notAfter = x509Certificate.getNotAfter();
        B1 b1I2 = B1.i(c0004b0I.b.h);
        y1 y1Var = new y1(notBefore);
        y1 y1Var2 = new y1(notAfter);
        U0 u0 = new U0();
        A1 a1 = new A1();
        a1.a = new X(true, 0, (InterfaceC0016g) new C0028m(2L), 1);
        u0.a = a1;
        a1.b = new C0028m(bigIntegerS);
        a1.d = b1I;
        a1.e = y1Var;
        a1.f = y1Var2;
        a1.g = b1I2;
        a1.h = v1VarI;
        Q0 q0 = new Q0();
        q0.a = new Hashtable();
        q0.b = new Vector();
        u0.b = q0;
        byte[] bArr2 = bArr != null ? r.r(bArr).a : bArr;
        if (p0 != null) {
            Vector vector = p0.b;
            int size = vector.size();
            C0036q[] c0036qArr = new C0036q[size];
            for (int i = 0; i != size; i++) {
                c0036qArr[i] = (C0036q) vector.elementAt(i);
            }
            z = false;
            for (int i2 = 0; i2 < size; i2++) {
                C0036q c0036q = c0036qArr[i2];
                O0 o0 = (O0) p0.a.get(c0036q);
                if (c0036q.a.equals("1.3.6.1.4.1.11129.2.1.17")) {
                    u0.a(new C0036q("1.3.6.1.4.1.11129.2.1.17"), false, bArr2);
                    z = true;
                } else {
                    Q0 q1 = (Q0) u0.b;
                    Hashtable hashtable = q1.a;
                    boolean zContainsKey = hashtable.containsKey(o0.a);
                    C0036q c0036q2 = o0.a;
                    if (zContainsKey) {
                        throw new IllegalArgumentException("extension " + c0036q2 + " already added");
                    }
                    q1.b.addElement(c0036q2);
                    hashtable.put(c0036q2, o0);
                }
            }
        } else {
            z = false;
        }
        if (!z) {
            u0.a(new C0036q("1.3.6.1.4.1.11129.2.1.17"), false, bArr2);
        }
        String sigAlgName = str != null ? str : x509Certificate.getSigAlgName();
        k1 k1Var = new k1();
        int i3 = u1.a;
        char[] charArray = sigAlgName.toCharArray();
        boolean z2 = false;
        for (int i4 = 0; i4 != charArray.length; i4++) {
            char c = charArray[i4];
            if ('a' <= c && 'z' >= c) {
                charArray[i4] = (char) (c - ' ');
                z2 = true;
            }
        }
        if (z2) {
            sigAlgName = new String(charArray);
        }
        C0036q c0036q3 = (C0036q) J0.a.get(sigAlgName);
        if (c0036q3 == null) {
            throw new IllegalArgumentException("Unknown signature type requested: ".concat(sigAlgName));
        }
        if (J0.b.contains(c0036q3)) {
            e = new E();
            e.a = c0036q3;
        } else {
            HashMap map = J0.c;
            e = map.containsKey(sigAlgName) ? new E(c0036q3, (InterfaceC0016g) map.get(sigAlgName)) : new E(c0036q3, C0029m0.a);
        }
        try {
            Signature signatureA = k1Var.a(e);
            signatureA.initSign(privateKey);
            s1 s1Var = new s1();
            s1Var.a = signatureA;
            A1 a2 = (A1) u0.a;
            a2.c = e;
            Q0 q2 = (Q0) u0.b;
            if (!q2.b.isEmpty()) {
                Vector vector2 = q2.b;
                int size2 = vector2.size();
                O0[] o0Arr = new O0[size2];
                for (int i5 = 0; i5 != vector2.size(); i5++) {
                    o0Arr[i5] = (O0) q2.a.get(vector2.elementAt(i5));
                }
                P0 p1 = new P0();
                p1.a = new Hashtable();
                p1.b = new Vector();
                for (int i6 = 0; i6 != size2; i6++) {
                    O0 o1 = o0Arr[i6];
                    p1.b.addElement(o1.a);
                    p1.a.put(o1.a, o1);
                }
                a2.i = p1;
                O0 o2 = (O0) p1.a.get(O0.e);
                if (o2 != null && o2.b) {
                    a2.j = true;
                }
            }
            try {
                w1 w1VarA = a2.a();
                w1VarA.e().l(s1Var);
                s1Var.close();
                try {
                    byte[] bArrSign = signatureA.sign();
                    C0018h c0018h = new C0018h();
                    c0018h.a(w1VarA);
                    c0018h.a(e);
                    c0018h.a(new C0017g0(bArrSign, 0));
                    C0038r0 c0038r0 = new C0038r0(c0018h);
                    c0038r0.c = -1;
                    C0004b0 c0004b0I2 = C0004b0.i(c0038r0);
                    P0 p2 = c0004b0I2.b.l;
                    try {
                        return (X509Certificate) CertificateFactory.getInstance("X.509").generateCertificate(new ByteArrayInputStream(c0004b0I2.g()));
                    } catch (IOException e2) {
                        C0002a1 c0002a1 = new C0002a1("exception parsing certificate: " + e2.getMessage());
                        c0002a1.a = e2;
                        throw c0002a1;
                    } catch (NoSuchProviderException e3) {
                        Z0 z0 = new Z0("cannot find required provider:" + e3.getMessage());
                        z0.a = e3;
                        throw z0;
                    }
                } catch (SignatureException e4) {
                    throw new r1("exception obtaining signature: " + e4.getMessage(), e4);
                }
            } catch (IOException unused) {
                throw new IllegalArgumentException("cannot produce certificate signature");
            }
        } catch (GeneralSecurityException e5) {
            j1 j1Var = new j1("cannot create signer: " + e5.getMessage());
            j1Var.a = e5;
            throw j1Var;
        }
    }
}
