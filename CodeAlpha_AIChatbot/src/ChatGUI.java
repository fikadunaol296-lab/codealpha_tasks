import java.awt.BorderLayout;
import java.awt.Font;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

/** Simple Swing chat window for the chatbot. */
public class ChatGUI extends JFrame {
    private final Chatbot bot = new Chatbot();
    private final JTextArea chatArea = new JTextArea();
    private final JTextField inputField = new JTextField();
    private final JButton sendButton = new JButton("Send");

    public ChatGUI() {
        super("CodeBot - CodeAlpha Java Chatbot");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(560, 520);
        setLocationRelativeTo(null);

        chatArea.setEditable(false);
        chatArea.setLineWrap(true);
        chatArea.setWrapStyleWord(true);
        chatArea.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 14));
        chatArea.setMargin(new java.awt.Insets(8, 8, 8, 8));

        inputField.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 14));

        JPanel bottom = new JPanel(new BorderLayout(6, 0));
        bottom.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
        bottom.add(inputField, BorderLayout.CENTER);
        bottom.add(sendButton, BorderLayout.EAST);

        add(new JScrollPane(chatArea), BorderLayout.CENTER);
        add(bottom, BorderLayout.SOUTH);

        sendButton.addActionListener(e -> send());
        inputField.addActionListener(e -> send());

        append("CodeBot", "Hi! Ask me about the CodeAlpha internship or Java. Type 'help' for ideas.");
        SwingUtilities.invokeLater(inputField::requestFocusInWindow);
    }

    private void send() {
        String text = inputField.getText().trim();
        if (text.isEmpty()) return;
        inputField.setText("");
        append("You", text);

        String answer = bot.reply(text);
        boolean done = bot.isFinished();

        // A short delay makes the conversation feel more natural.
        Timer timer = new Timer(350, e -> {
            append("CodeBot", answer);
            if (done) {
                inputField.setEnabled(false);
                sendButton.setEnabled(false);
                Timer closer = new Timer(1200, ev -> dispose());
                closer.setRepeats(false);
                closer.start();
            }
        });
        timer.setRepeats(false);
        timer.start();
    }

    private void append(String who, String message) {
        chatArea.append(who + ": " + message + "\n\n");
        chatArea.setCaretPosition(chatArea.getDocument().getLength());
    }

    public static void launch() {
        SwingUtilities.invokeLater(() -> new ChatGUI().setVisible(true));
    }
}
