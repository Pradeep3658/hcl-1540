package ocp;

public class ExpressShipping implements Shipping {

    @Override
    public double calculateCost() {
        return 100;
    }
}