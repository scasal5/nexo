package nexo.bytecode;

/** Clase fija, usada solo como material de lectura por ClassSymbolReaderTest. */
class Fixture extends java.io.Writer {

    private int contador;

    private void incrementar() {
        contador++;
    }

    private void incrementar(int paso) {
        contador += paso;
    }

    @Override
    public void write(char[] cbuf, int off, int len) {
        incrementar(len);
    }

    @Override
    public void flush() {
    }

    @Override
    public void close() {
    }
}
