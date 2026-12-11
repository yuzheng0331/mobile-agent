package defpackage;

import java.util.HashMap;

/* JADX INFO: loaded from: assets/cp.dat */
public final class K0 {
    public static final HashMap a;
    public static final HashMap b;

    static {
        HashMap map = new HashMap();
        a = map;
        HashMap map2 = new HashMap();
        b = map2;
        map.put(l1.g, "RSASSA-PSS");
        map.put(N0.a, "ED25519");
        map.put(N0.b, "ED448");
        map.put(new C0036q("1.2.840.113549.1.1.5"), "SHA1WITHRSA");
        map.put(l1.k, "SHA224WITHRSA");
        map.put(l1.h, "SHA256WITHRSA");
        map.put(l1.i, "SHA384WITHRSA");
        map.put(l1.j, "SHA512WITHRSA");
        map.put(InterfaceC0001a0.a, "SHAKE128WITHRSAPSS");
        map.put(InterfaceC0001a0.b, "SHAKE256WITHRSAPSS");
        map.put(InterfaceC0013e0.c, "GOST3411WITHGOST3410");
        map.put(InterfaceC0013e0.d, "GOST3411WITHECGOST3410");
        map.put(q1.c, "GOST3411-2012-256WITHECGOST3410-2012-256");
        map.put(q1.d, "GOST3411-2012-512WITHECGOST3410-2012-512");
        map.put(Z.a, "SHA1WITHPLAIN-ECDSA");
        map.put(Z.b, "SHA224WITHPLAIN-ECDSA");
        map.put(Z.c, "SHA256WITHPLAIN-ECDSA");
        map.put(Z.d, "SHA384WITHPLAIN-ECDSA");
        map.put(Z.e, "SHA512WITHPLAIN-ECDSA");
        map.put(Z.g, "SHA3-224WITHPLAIN-ECDSA");
        map.put(Z.h, "SHA3-256WITHPLAIN-ECDSA");
        map.put(Z.i, "SHA3-384WITHPLAIN-ECDSA");
        map.put(Z.j, "SHA3-512WITHPLAIN-ECDSA");
        map.put(Z.f, "RIPEMD160WITHPLAIN-ECDSA");
        map.put(M0.a, "SHA1WITHCVC-ECDSA");
        map.put(M0.b, "SHA224WITHCVC-ECDSA");
        map.put(M0.c, "SHA256WITHCVC-ECDSA");
        map.put(M0.d, "SHA384WITHCVC-ECDSA");
        map.put(M0.e, "SHA512WITHCVC-ECDSA");
        map.put(Y0.a, "XMSS");
        map.put(Y0.b, "XMSSMT");
        map.put(x1.e, "RIPEMD128WITHRSA");
        map.put(x1.d, "RIPEMD160WITHRSA");
        map.put(x1.f, "RIPEMD256WITHRSA");
        map.put(new C0036q("1.2.840.113549.1.1.4"), "MD5WITHRSA");
        map.put(new C0036q("1.2.840.113549.1.1.2"), "MD2WITHRSA");
        map.put(new C0036q("1.2.840.10040.4.3"), "SHA1WITHDSA");
        map.put(D1.a, "SHA1WITHECDSA");
        map.put(D1.b, "SHA224WITHECDSA");
        map.put(D1.c, "SHA256WITHECDSA");
        map.put(D1.d, "SHA384WITHECDSA");
        map.put(D1.e, "SHA512WITHECDSA");
        map.put(InterfaceC0001a0.c, "SHAKE128WITHECDSA");
        map.put(InterfaceC0001a0.d, "SHAKE256WITHECDSA");
        map.put(i1.c, "SHA1WITHRSA");
        map.put(i1.b, "SHA1WITHDSA");
        map.put(g1.v, "SHA224WITHDSA");
        map.put(g1.w, "SHA256WITHDSA");
        map2.put(i1.a, "SHA1");
        map2.put(g1.d, "SHA224");
        map2.put(g1.a, "SHA256");
        map2.put(g1.b, "SHA384");
        map2.put(g1.c, "SHA512");
        map2.put(g1.g, "SHA3-224");
        map2.put(g1.h, "SHA3-256");
        map2.put(g1.i, "SHA3-384");
        map2.put(g1.j, "SHA3-512");
        map2.put(x1.b, "RIPEMD128");
        map2.put(x1.a, "RIPEMD160");
        map2.put(x1.c, "RIPEMD256");
    }

    public static String a(C0036q c0036q) {
        String str = (String) b.get(c0036q);
        return str != null ? str : c0036q.a;
    }
}
