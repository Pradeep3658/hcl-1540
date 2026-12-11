package ocp;

public class StandardShipping implements Shipping {

    @Override
    public double calculateCost() {
        return 50;
    }
}