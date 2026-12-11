package defpackage;

/* JADX INFO: renamed from: b, reason: case insensitive filesystem */
/* JADX INFO: loaded from: assets/cp.dat */
public final class C0003b {
    public final Class a;
    public final /* synthetic */ int b;

    public C0003b(Class cls, int i) {
        this.b = i;
        this.a = cls;
    }

    public final void a(AbstractC0045v abstractC0045v) {
        if (!this.a.isInstance(abstractC0045v)) {
            throw new IllegalStateException("unexpected object: ".concat(abstractC0045v.getClass().getName()));
        }
    }

    public AbstractC0045v b(AbstractC0051y abstractC0051y) {
        switch (this.b) {
            case 0:
                return abstractC0051y.x();
            case 5:
                return abstractC0051y.y();
            case 6:
                return abstractC0051y;
            case 7:
                return abstractC0051y.z();
            default:
                throw new IllegalStateException("unexpected implicit constructed encoding");
        }
    }

    /* JADX WARN: Can't fix incorrect switch cases order, some code will duplicate */
    public final AbstractC0045v c(X x, boolean z) {
        AbstractC0051y u;
        AbstractC0045v c0025k0;
        AbstractC0045v abstractC0045vB;
        if (128 != x.b) {
            throw new IllegalStateException("this method only valid for CONTEXT_SPECIFIC tags");
        }
        InterfaceC0016g interfaceC0016g = x.d;
        if (!z) {
            int i = x.a;
            if (1 == i) {
                throw new IllegalStateException("object explicit - implicit expected.");
            }
            AbstractC0045v abstractC0045vE = interfaceC0016g.e();
            if (i != 3) {
                if (i != 4) {
                    a(abstractC0045vE);
                    c0025k0 = abstractC0045vE;
                } else if (abstractC0045vE instanceof AbstractC0051y) {
                    abstractC0045vB = b((AbstractC0051y) abstractC0045vE);
                } else {
                    C0033o0 c0033o0 = (C0033o0) abstractC0045vE;
                    c0025k0 = c0033o0;
                    switch (this.b) {
                        case 0:
                            abstractC0045vB = AbstractC0006c.r(c0033o0.a);
                            break;
                        case 1:
                            abstractC0045vB = C0012e.r(c0033o0.a);
                            break;
                        case 2:
                            c0025k0 = new C0025k0(c0033o0.a);
                            break;
                        case 3:
                            c0025k0 = new C0028m(c0033o0.a);
                            break;
                        case 4:
                            byte[] bArr = c0033o0.a;
                            AbstractC0045v abstractC0045v = (C0036q) C0036q.c.get(new C0034p(bArr));
                            c0025k0 = abstractC0045v;
                            if (abstractC0045v == null) {
                                c0025k0 = new C0036q(bArr, false);
                            }
                            break;
                        case 5:
                            break;
                        default:
                            throw new IllegalStateException("unexpected implicit primitive encoding");
                    }
                }
                abstractC0045vB = c0025k0;
            } else {
                switch (x.e) {
                    case 0:
                        u = new U(abstractC0045vE);
                        break;
                    case 1:
                        C0038r0 c0038r0 = new C0038r0(abstractC0045vE);
                        c0038r0.c = -1;
                        u = c0038r0;
                        break;
                    default:
                        E0 e0 = new E0(abstractC0045vE);
                        e0.c = -1;
                        u = e0;
                        break;
                }
                abstractC0045vB = b(u);
            }
        } else {
            if (!x.t()) {
                throw new IllegalStateException("object explicit - implicit expected.");
            }
            AbstractC0045v abstractC0045vE2 = interfaceC0016g.e();
            a(abstractC0045vE2);
            abstractC0045vB = abstractC0045vE2;
        }
        a(abstractC0045vB);
        return abstractC0045vB;
    }

    public final boolean equals(Object obj) {
        return this == obj;
    }
}
