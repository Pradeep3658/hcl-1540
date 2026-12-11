package ocp;

public class Main {

    public static void main(String[] args) {

        ShippingService service = new ShippingService();

        service.printCost(new StandardShipping());

        service.printCost(new ExpressShipping());
    }
}