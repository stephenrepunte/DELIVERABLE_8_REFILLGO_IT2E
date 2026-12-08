package ui;

import dao.ActivityLogDao;
import dao.RefillOrderDao;
import dao.UserDao;
import model.RefillOrder;
import model.User;
import java.sql.SQLException;
import java.util.List;
import java.util.Locale;
import java.util.Scanner;

public class MenuUI {
    private final Scanner scanner;
    private final UserDao userDao;
    private final ActivityLogDao activityLogDao;
    private final RefillOrderDao refillOrderDao;

    public MenuUI(Scanner scanner, UserDao userDao, ActivityLogDao activityLogDao, RefillOrderDao refillOrderDao) {
        this.scanner = scanner;
        this.userDao = userDao;
        this.activityLogDao = activityLogDao;
        this.refillOrderDao = refillOrderDao;
    }

    public void openRoleMenu(User user) {
        switch (user.roles().toLowerCase()) {
            case "admin/owner" -> new AdminMenu(scanner, userDao, activityLogDao).start(user);
            case "staff" -> new StaffMenu(scanner, refillOrderDao).start(user);
            case "customer" -> customerMenu(user);
            default -> System.out.println("Unknown role. Access denied.");
        }
    }

    private void customerMenu(User user) {
        boolean running = true;
        while (running) {
            System.out.println("\n--- CUSTOMER MENU ---");
            System.out.println("Welcome, " + user.username() + "!");
            System.out.println("1. View Customer Account");
            System.out.println("2. Request Refill Order");
            System.out.println("3. View Refill Status");
            System.out.println("4. Logout");
            System.out.print("Choose: ");
            switch (readInt()) {
                case 1 -> System.out.printf("Username: %s%nRole: %s%nStatus: %s%n", user.username(), user.roles(), user.status());
                case 2 -> requestRefill(user);
                case 3 -> viewRefillStatus(user);
                case 4 -> running = false;
                default -> System.out.println("Invalid choice.");
            }
        }
    }

    private void requestRefill(User user) {
        System.out.print("Item refilled (e.g. 5-gallon water, LPG 11kg): ");
        String item = scanner.nextLine().trim();
        if (item.isBlank()) {
            System.out.println("Item cannot be empty. Order cancelled.");
            return;
        }
        int quantity;
        while (true) {
            System.out.print("Quantity: ");
            quantity = readInt();
            if (quantity > 0) break;
            System.out.println("Please enter a number greater than 0.");
        }
        double total;
        while (true) {
            System.out.print("Total amount (P): ");
            try {
                total = Double.parseDouble(scanner.nextLine().trim());
                if (total >= 0 && !Double.isNaN(total) && !Double.isInfinite(total)) break;
            } catch (NumberFormatException ignored) {
                // fall through to re-prompt
            }
            System.out.println("Invalid amount. Enter a number such as 150 or 150.50.");
        }
        try {
            int id = refillOrderDao.requestRefill(user.id(), user.username(), item, quantity, total);
            System.out.println("Refill order #" + id + " recorded. Status: PENDING");
        } catch (SQLException e) {
            System.out.println("Could not process refill: " + e.getMessage());
        }
    }

    private void viewRefillStatus(User user) {
        try {
            List<RefillOrder> orders = refillOrderDao.getOrdersByCustomer(user.username());
            String border = "+-------+------------------+-----+------------+------------+---------------------+";
            System.out.println("\n--- My Refill Orders ---");
            System.out.println(border);
            System.out.printf("| %-5s | %-16s | %-3s | %-10s | %-10s | %-19s |%n",
                    "ID", "ITEM", "QTY", "TOTAL", "STATUS", "DATE");
            System.out.println(border);
            for (RefillOrder o : orders) {
                System.out.printf("| %-5s | %-16.16s | %-3s | %-10s | %-10.10s | %-19.19s |%n",
                        o.id(), o.item(), o.quantity(),
                        String.format(Locale.ROOT, "P%.2f", o.totalAmount()), o.status(), o.createdAt());
            }
            System.out.println(border);
            if (orders.isEmpty()) System.out.println("You have no refill orders yet.");
        } catch (SQLException e) {
            System.out.println("Could not load your refill orders: " + e.getMessage());
        }
    }

    private int readInt() {
        String value = scanner.nextLine().trim();
        try { return Integer.parseInt(value); }
        catch (NumberFormatException e) { return -1; }
    }
}
