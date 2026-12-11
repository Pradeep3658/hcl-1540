package isp;

public class Main {

    public static void main(String[] args) {

        SimplePrinter simple = new SimplePrinter();
        simple.print();

        MultiFunctionPrinter multi =
                new MultiFunctionPrinter();

        multi.print();
        multi.scan();
        multi.fax();
    }
}