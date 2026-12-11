package defpackage;

import java.io.IOException;
import java.security.AlgorithmParameters;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.Signature;
import java.security.spec.PSSParameterSpec;
import java.util.HashMap;

/* JADX INFO: loaded from: assets/cp.dat */
public final class k1 {
    public static final HashMap a;
    public static final K0 b;

    static {
        HashMap map = new HashMap();
        a = map;
        HashMap map2 = new HashMap();
        HashMap map3 = new HashMap();
        HashMap map4 = new HashMap();
        HashMap map5 = new HashMap();
        b = new K0();
        map.put(i1.a, "SHA1");
        map.put(g1.d, "SHA224");
        map.put(g1.a, "SHA256");
        map.put(g1.b, "SHA384");
        map.put(g1.c, "SHA512");
        map.put(x1.b, "RIPEMD128");
        map.put(x1.a, "RIPEMD160");
        map.put(x1.c, "RIPEMD256");
        map2.put(l1.a, "RSA/ECB/PKCS1Padding");
        map2.put(InterfaceC0013e0.b, "ECGOST3410");
        C0036q c0036q = l1.w;
        map3.put(c0036q, "DESEDEWrap");
        map3.put(l1.x, "RC2Wrap");
        C0036q c0036q2 = g1.q;
        map3.put(c0036q2, "AESWrap");
        C0036q c0036q3 = g1.s;
        map3.put(c0036q3, "AESWrap");
        C0036q c0036q4 = g1.u;
        map3.put(c0036q4, "AESWrap");
        C0036q c0036q5 = h1.a;
        map3.put(c0036q5, "CamelliaWrap");
        C0036q c0036q6 = h1.b;
        map3.put(c0036q6, "CamelliaWrap");
        C0036q c0036q7 = h1.c;
        map3.put(c0036q7, "CamelliaWrap");
        C0036q c0036q8 = InterfaceC0005b1.a;
        map3.put(c0036q8, "SEEDWrap");
        C0036q c0036q9 = l1.n;
        map3.put(c0036q9, "DESede");
        map5.put(c0036q, 192);
        map5.put(c0036q2, 128);
        map5.put(c0036q3, 192);
        map5.put(c0036q4, 256);
        map5.put(c0036q5, 128);
        map5.put(c0036q6, 192);
        map5.put(c0036q7, 256);
        map5.put(c0036q8, 128);
        map5.put(c0036q9, 192);
        map4.put(g1.o, "AES");
        map4.put(g1.p, "AES");
        map4.put(g1.r, "AES");
        map4.put(g1.t, "AES");
        map4.put(c0036q9, "DESede");
        map4.put(l1.o, "RC2");
    }

    /* JADX WARN: Code duplicated, block: B:71:0x0183 A[EXC_TOP_SPLITTER, SYNTHETIC] */
    public final Signature a(E e) {
        String string;
        Signature signature;
        AbstractC0051y abstractC0051yT;
        MessageDigest messageDigest;
        String str;
        C0029m0 c0029m0;
        StringBuilder sb;
        String strA;
        b.getClass();
        InterfaceC0016g interfaceC0016g = e.b;
        C0036q c0036q = e.a;
        if (interfaceC0016g == null || (c0029m0 = C0029m0.a) == interfaceC0016g || c0029m0.i(interfaceC0016g.e()) || !c0036q.n(l1.g)) {
            HashMap map = K0.a;
            string = map.containsKey(c0036q) ? (String) map.get(c0036q) : c0036q.a;
        } else {
            p1 p1VarI = p1.i(interfaceC0016g);
            E e2 = p1VarI.b;
            boolean zN = e2.a.n(l1.f);
            E e3 = p1VarI.a;
            if (zN) {
                C0036q c0036q2 = E.i(e2.b).a;
                boolean zN2 = c0036q2.n(e3.a);
                C0036q c0036q3 = e3.a;
                if (zN2) {
                    string = K0.a(c0036q3) + "WITHRSAANDMGF1";
                } else {
                    sb = new StringBuilder();
                    sb.append(K0.a(c0036q3));
                    sb.append("WITHRSAANDMGF1USING");
                    strA = K0.a(c0036q2);
                }
            } else {
                sb = new StringBuilder();
                sb.append(K0.a(e3.a));
                sb.append("WITHRSAAND");
                strA = e2.a.a;
            }
            sb.append(strA);
            string = sb.toString();
        }
        try {
            signature = Signature.getInstance(string);
        } catch (NoSuchAlgorithmException e4) {
            if (!string.endsWith("WITHRSAANDMGF1")) {
                throw e4;
            }
            signature = Signature.getInstance(string.substring(0, string.indexOf(87)) + "WITHRSASSA-PSS");
        }
        if (c0036q.n(l1.g) && (abstractC0051yT = AbstractC0051y.t(e.b)) != null && abstractC0051yT.w() != 0) {
            p1 p1VarI2 = p1.i(abstractC0051yT);
            if (p1VarI2.b.a.n(l1.f)) {
                E eI = E.i(p1VarI2.b.b);
                E e5 = p1VarI2.a;
                boolean zEquals = e5.equals(eI);
                C0036q c0036q4 = e5.a;
                if (zEquals) {
                    try {
                        boolean zN3 = c0036q4.n(g1.n);
                        InterfaceC0016g interfaceC0016g2 = e5.b;
                        if (zN3) {
                            str = "SHAKE256-" + C0028m.r(interfaceC0016g2).s();
                        } else if (c0036q4.n(g1.m)) {
                            str = "SHAKE128-" + C0028m.r(interfaceC0016g2).s();
                        } else {
                            str = (String) f1.a.get(c0036q4);
                            if (str == null) {
                                str = c0036q4.a;
                            }
                        }
                        messageDigest = MessageDigest.getInstance(str);
                    } catch (NoSuchAlgorithmException e6) {
                        HashMap map2 = a;
                        if (map2.get(c0036q4) == null) {
                            throw e6;
                        }
                        messageDigest = MessageDigest.getInstance((String) map2.get(c0036q4));
                    }
                    if (p1VarI2.c.s().intValue() != messageDigest.getDigestLength()) {
                        AlgorithmParameters algorithmParameters = AlgorithmParameters.getInstance("PSS");
                        algorithmParameters.init(abstractC0051yT.g());
                        signature.setParameter(algorithmParameters.getParameterSpec(PSSParameterSpec.class));
                    }
                } else {
                    AlgorithmParameters algorithmParameters2 = AlgorithmParameters.getInstance("PSS");
                    algorithmParameters2.init(abstractC0051yT.g());
                    signature.setParameter(algorithmParameters2.getParameterSpec(PSSParameterSpec.class));
                }
            } else {
                try {
                    AlgorithmParameters algorithmParameters3 = AlgorithmParameters.getInstance("PSS");
                    algorithmParameters3.init(abstractC0051yT.g());
                    signature.setParameter(algorithmParameters3.getParameterSpec(PSSParameterSpec.class));
                } catch (IOException e7) {
                    throw new GeneralSecurityException("unable to process PSS parameters: " + e7.getMessage());
                }
            }
        }
        return signature;
    }
}
