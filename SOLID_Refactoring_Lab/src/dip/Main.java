package dip;

public class Main {

    public static void main(String[] args) {

        // Normal implementation
        NotificationService service =
                new NotificationService(new EmailNotifier());

        service.notifyUser("Welcome Student");

        // Testing with fake implementation
        FakeNotifier fake = new FakeNotifier();

        NotificationService testService =
                new NotificationService(fake);

        testService.notifyUser("Test Message");

        if ("Test Message".equals(fake.lastMessage)) {
            System.out.println("Test Passed");
        } else {
            throw new AssertionError("Test Failed");
        }
    }
}