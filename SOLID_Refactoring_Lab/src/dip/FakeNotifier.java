package dip;

public class FakeNotifier implements Notifier {

    public String lastMessage;

    @Override
    public void send(String message) {

        lastMessage = message;

        System.out.println("Fake notification: " + message);
    }
}