package ocp;

public class ShippingService {

    public void printCost(Shipping shipping) {

        System.out.println(
                "Shipping cost: " + shipping.calculateCost()
        );
    }
}