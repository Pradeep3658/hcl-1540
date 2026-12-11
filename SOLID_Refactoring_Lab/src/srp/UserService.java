package srp;

public class UserService {

    private final UserValidator validator =
            new UserValidator();

    private final UserRepository repository =
            new UserRepository();

    private final EmailService emailService =
            new EmailService();

    public void register(String email) {

        validator.validate(email);
        repository.save(email);
        emailService.sendEmail(email);
    }
}