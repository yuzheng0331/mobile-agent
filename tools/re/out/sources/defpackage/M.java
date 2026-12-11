package defpackage;

/* JADX INFO: loaded from: assets/cp.dat */
public final class M extends AbstractC0000a {
    public final /* synthetic */ int b;

    /* JADX WARN: 'super' call moved to the top of the method (can break code semantics) */
    public /* synthetic */ M(X x, int i) {
        super(x);
        this.b = i;
    }

    @Override // defpackage.AbstractC0000a, defpackage.AbstractC0045v
    public AbstractC0045v p() {
        switch (this.b) {
            case 1:
                return this;
            default:
                return super.p();
        }
    }

    @Override // defpackage.AbstractC0000a, defpackage.AbstractC0045v
    public AbstractC0045v q() {
        switch (this.b) {
            case 1:
                return this;
            default:
                return super.q();
        }
    }
}
