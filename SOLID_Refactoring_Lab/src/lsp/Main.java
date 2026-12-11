package lsp;

public class Main {

    public static void main(String[] args) {

        Bird bird1 = new Sparrow();
        Bird bird2 = new Penguin();

        bird1.eat();
        bird2.eat();

        FlyingBird flyingBird = new Sparrow();
        flyingBird.fly();
    }
}