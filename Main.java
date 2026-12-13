
import com.sun.net.httpserver.HttpServer;
import com.sun.net.httpserver.HttpExchange;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.*;

// Student class
class Student {
    private final int id;
    private String name;
    private double marks;

    Student(int id, String name, double marks) {
        this.id = id;
        update(name, marks);
    }

    int getId() {
        return id;
    }

    String getName() {
        return name;
    }

    double getMarks() {
        return marks;
    }

    void update(String name, double marks) {
        this.name = name;
        this.marks = marks;
    }

    // Calculate grade
    String getGrade() {
        if (marks >= 90)
            return "A+";
        if (marks >= 80)
            return "A";
        if (marks >= 70)
            return "B";
        if (marks >= 60)
            return "C";
        if (marks >= 40)
            return "D";
        return "Fail";
    }
}

public class Main {

    private static final ArrayList<Student> students = new ArrayList<>();
    private static String template;

    public static void main(String[] args) throws IOException {

        template = new String(
                Files.readAllBytes(Paths.get("index.html")),
                StandardCharsets.UTF_8);

        // Start Java HTTP Server
        int port = Integer.parseInt(
                System.getenv().getOrDefault("PORT", "8080"));

        HttpServer server = HttpServer.create(
                new InetSocketAddress("0.0.0.0", port), 0);

        server.createContext("/", Main::handleRequest);
        server.start();

        System.out.println("Student Management System is running!");
        System.out.println("Open http://localhost:" + port + " in your browser.");
    }

    // Search student
    static Student searchStudent(int id) {
        for (Student student : students) {
            if (student.getId() == id)
                return student;
        }
        return null;
    }

    // Handle browser requests
    static synchronized void handleRequest(HttpExchange exchange)
            throws IOException {

        String path = exchange.getRequestURI().getPath();
        String method = exchange.getRequestMethod();

        try {
            if (method.equals("GET") && path.equals("/")) {

                Map<String, String> params = parse(exchange.getRequestURI().getRawQuery());

                String query = params.getOrDefault("q", "").trim();

                Student editing = null;

                if (params.containsKey("edit")) {
                    editing = searchStudent(
                            Integer.parseInt(params.get("edit")));

                    if (editing == null)
                        throw new IllegalArgumentException("Student not found.");
                }

                send(exchange, 200, render(
                        query, editing,
                        params.getOrDefault("message", ""), ""));

            } else if (method.equals("POST") &&
                    Arrays.asList("/add", "/update", "/delete").contains(path)) {

                Map<String, String> data = parse(
                        new String(exchange.getRequestBody().readAllBytes(),
                                StandardCharsets.UTF_8));

                int id = Integer.parseInt(data.getOrDefault("id", ""));

                if (id <= 0)
                    throw new IllegalArgumentException(
                            "Student ID must be positive.");

                Student student = searchStudent(id);
                String message;

                // Delete student
                if (path.equals("/delete")) {

                    if (student == null)
                        throw new IllegalArgumentException("Student not found.");

                    students.remove(student);
                    message = "Student deleted successfully.";

                } else {

                    String name = data.getOrDefault("name", "").trim();

                    double marks = Double.parseDouble(
                            data.getOrDefault("marks", ""));

                    if (name.isEmpty())
                        throw new IllegalArgumentException("Please enter a name.");

                    if (!Double.isFinite(marks) || marks < 0 || marks > 100)
                        throw new IllegalArgumentException(
                                "Marks must be between 0 and 100.");

                    // Add student
                    if (path.equals("/add")) {

                        if (student != null)
                            throw new IllegalArgumentException(
                                    "Student ID already exists.");

                        students.add(new Student(id, name, marks));

                        message = "Student added successfully.";

                    } else {

                        // Update student
                        if (student == null)
                            throw new IllegalArgumentException("Student not found.");

                        student.update(name, marks);

                        message = "Student updated successfully.";
                    }
                }

                exchange.getResponseHeaders().set(
                        "Location",
                        "/?message=" + URLEncoder.encode(
                                message, StandardCharsets.UTF_8));

                exchange.sendResponseHeaders(303, -1);

            } else {
                send(exchange, 404, "Page not found.");
            }

        } catch (NumberFormatException e) {

            send(exchange, 400, render(
                    "", null, "",
                    "Please enter a valid numeric ID and marks."));

        } catch (IllegalArgumentException e) {

            send(exchange, 400, render(
                    "", null, "", e.getMessage()));

        } finally {
            exchange.close();
        }
    }

    // Read HTML form data
    static Map<String, String> parse(String input) {

        Map<String, String> result = new HashMap<>();

        if (input == null || input.isEmpty())
            return result;

        for (String field : input.split("&")) {

            String[] pair = field.split("=", 2);

            result.put(
                    URLDecoder.decode(pair[0], StandardCharsets.UTF_8),
                    pair.length == 2
                            ? URLDecoder.decode(pair[1], StandardCharsets.UTF_8)
                            : "");
        }

        return result;
    }

    // Escape user input for safe HTML display
    static String escape(String s) {
        return s.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }

    // Generate HTML content
    static String render(String query, Student editing,
            String message, String error) {

        StringBuilder rows = new StringBuilder();

        double total = 0;
        int passed = 0;

        for (Student s : students) {

            total += s.getMarks();

            if (s.getMarks() >= 40)
                passed++;

            if (!query.isEmpty() &&
                    !String.valueOf(s.getId()).contains(query) &&
                    !s.getName().toLowerCase(Locale.ROOT)
                            .contains(query.toLowerCase(Locale.ROOT)))
                continue;

            rows.append("<tr><td>#")
                    .append(s.getId())
                    .append("</td><td><strong>")
                    .append(escape(s.getName()))
                    .append("</strong></td><td>")
                    .append(String.format(Locale.ROOT, "%.1f", s.getMarks()))
                    .append("</td><td><span class='grade ")
                    .append(s.getGrade().equals("Fail") ? "fail" : "pass")
                    .append("'>")
                    .append(s.getGrade())
                    .append("</span></td><td><div class='actions'>")
                    .append("<a class='edit' href='/?edit=")
                    .append(s.getId())
                    .append("'>Edit</a>")
                    .append("<form method='post' action='/delete'>")
                    .append("<input type='hidden' name='id' value='")
                    .append(s.getId())
                    .append("'>")
                    .append("<button class='delete' type='submit'>Delete</button>")
                    .append("</form></div></td></tr>");
        }

        if (rows.length() == 0) {
            rows.append("<tr><td colspan='5' class='empty'>")
                    .append(query.isEmpty()
                            ? "No students yet. Add your first student using the form."
                            : "No matching students found.")
                    .append("</td></tr>");
        }

        Map<String, String> values = new HashMap<>();

        values.put("COUNT", String.valueOf(students.size()));

        values.put("AVERAGE", students.isEmpty()
                ? "—"
                : String.format(Locale.ROOT, "%.1f", total / students.size()));

        values.put("PASSED", String.valueOf(passed));
        values.put("ROWS", rows.toString());
        values.put("QUERY", escape(query));

        values.put("FORM_TITLE",
                editing == null ? "Add student" : "Edit student");

        values.put("FORM_ACTION",
                editing == null ? "/add" : "/update");

        values.put("BUTTON",
                editing == null ? "Add student" : "Save changes");

        values.put("ID",
                editing == null ? "" : String.valueOf(editing.getId()));

        values.put("READONLY",
                editing == null ? "" : "readonly");

        values.put("NAME",
                editing == null ? "" : escape(editing.getName()));

        values.put("MARKS",
                editing == null ? "" : String.valueOf(editing.getMarks()));

        values.put("CANCEL",
                editing == null ? "" : "<a class='clear' href='/'>Cancel</a>");

        values.put("NOTICE",
                !error.isEmpty()
                        ? "<div class='notice error' role='alert'>" + escape(error) + "</div>"
                        : !message.isEmpty()
                                ? "<div class='notice' role='status'>" + escape(message) + "</div>"
                                : "");

        java.util.regex.Matcher matcher = java.util.regex.Pattern
                .compile("\\{\\{([A-Z_]+)\\}\\}")
                .matcher(template);

        StringBuffer html = new StringBuffer();

        while (matcher.find()) {
            matcher.appendReplacement(
                    html,
                    java.util.regex.Matcher.quoteReplacement(
                            values.getOrDefault(matcher.group(1), "")));
        }

        matcher.appendTail(html);

        return html.toString();
    }

    // Send HTML response to browser
    static void send(HttpExchange exchange, int status, String html)
            throws IOException {

        byte[] bytes = html.getBytes(StandardCharsets.UTF_8);

        exchange.getResponseHeaders().set(
                "Content-Type", "text/html; charset=UTF-8");

        exchange.sendResponseHeaders(status, bytes.length);
        exchange.getResponseBody().write(bytes);
    }
}
