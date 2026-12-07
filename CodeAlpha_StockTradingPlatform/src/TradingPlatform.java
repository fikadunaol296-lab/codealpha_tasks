import java.io.IOException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.Scanner;

/** Console-based stock trading simulator. */
public class TradingPlatform {
    private static final double STARTING_CASH = 10000.00;
    private static final Path SAVE_FILE = Paths.get("portfolio.txt");

    private static final Scanner in = new Scanner(System.in);
    private static final DataStore store = new DataStore(SAVE_FILE);

    private static Market market;
    private static User user;
    private static int day;

    public static void main(String[] args) {
        if (!startSession()) return;
        System.out.println("\n=== Welcome to the Stock Trading Platform, " + user.getName() + "! ===");

        boolean running = true;
        while (running) {
            printMenu();
            if (!in.hasNextLine()) {
                saveQuietly();
                System.out.println("\nInput ended. Portfolio saved. Goodbye!");
                break;
            }
            switch (in.nextLine().trim()) {
                case "1" -> showMarket();
                case "2" -> trade(true);
                case "3" -> trade(false);
                case "4" -> showPortfolio();
                case "5" -> showTransactions();
                case "6" -> showPerformance();
                case "7" -> advanceDay();
                case "8" -> {
                    saveQuietly();
                    System.out.println("Portfolio saved. Happy trading!");
                    running = false;
                }
                default -> System.out.println("Invalid option, try again.");
            }
        }
    }

    private static boolean startSession() {
        if (store.exists()) {
            try {
                DataStore.Session s = store.load();
                user = s.user();
                market = s.market();
                day = s.day();
                System.out.println("Loaded saved portfolio for " + user.getName() + " (day " + day + ").");
                return true;
            } catch (IOException | RuntimeException e) {
                System.out.println("Saved file could not be read (" + e.getMessage() + ").");
                try {
                    System.out.println("Preserved the unreadable file as " + store.backupCorruptFile() + ".");
                } catch (IOException backupError) {
                    System.out.println("Could not preserve the saved file: " + backupError.getMessage());
                    System.out.println("Stopping so the unreadable save is not overwritten.");
                    return false;
                }
            }
        }
        System.out.print("Enter your name: ");
        if (!in.hasNextLine()) {
            System.out.println("\nNo input provided. Exiting.");
            return false;
        }
        String name = in.nextLine().replace("|", " ").trim();
        if (name.isEmpty()) name = "Trader";
        market = new Market();
        user = new User(name, STARTING_CASH);
        day = 0;
        user.recordSnapshot(day, market);
        return true;
    }

    private static void printMenu() {
        System.out.printf("%n[Day %d | Cash $%,.2f | Portfolio $%,.2f]%n", day, user.getCash(), user.totalValue(market));
        System.out.println("1. Market data");
        System.out.println("2. Buy stock");
        System.out.println("3. Sell stock");
        System.out.println("4. My portfolio");
        System.out.println("5. Transaction history");
        System.out.println("6. Performance over time");
        System.out.println("7. Advance to next day");
        System.out.println("8. Save and exit");
        System.out.print("Choose: ");
    }

    private static void showMarket() {
        System.out.println("\n------------------ MARKET DATA ------------------");
        System.out.printf("%-6s %-18s %10s %9s %8s%n", "Symbol", "Company", "Price", "Change", "%");
        for (Stock s : market.all()) {
            System.out.printf("%-6s %-18s %10.2f %+9.2f %+7.2f%%%n",
                    s.getSymbol(), s.getName(), s.getPrice(), s.getChange(), s.getChangePercent());
        }
    }

    private static void trade(boolean buying) {
        showMarket();
        System.out.print("Symbol: ");
        if (!in.hasNextLine()) return;
        Stock stock = market.get(in.nextLine().trim());
        if (stock == null) {
            System.out.println("Unknown symbol.");
            return;
        }
        System.out.printf("%s is $%.2f. Quantity to %s: ", stock.getSymbol(), stock.getPrice(), buying ? "buy" : "sell");
        if (!in.hasNextLine()) return;
        int qty;
        try {
            qty = Integer.parseInt(in.nextLine().trim());
        } catch (NumberFormatException e) {
            System.out.println("Please enter a whole number.");
            return;
        }
        try {
            if (buying) user.buy(stock, qty, day);
            else user.sell(stock, qty, day);
            System.out.printf("%s %d x %s at $%.2f (total $%,.2f).%n",
                    buying ? "Bought" : "Sold", qty, stock.getSymbol(), stock.getPrice(), qty * stock.getPrice());
            user.recordSnapshot(day, market);
            saveQuietly();
        } catch (IllegalArgumentException | IllegalStateException e) {
            System.out.println("Trade failed: " + e.getMessage());
        }
    }

    private static void showPortfolio() {
        System.out.println("\n------------------------ PORTFOLIO ------------------------");
        if (user.getHoldings().isEmpty()) {
            System.out.println("You do not own any stocks yet.");
        } else {
            System.out.printf("%-6s %5s %10s %10s %12s %10s%n", "Symbol", "Qty", "Avg cost", "Price", "Value", "P/L");
            for (Holding h : user.getHoldings().values()) {
                double price = market.get(h.getSymbol()).getPrice();
                double value = price * h.getQuantity();
                double pl = (price - h.getAvgCost()) * h.getQuantity();
                System.out.printf("%-6s %5d %10.2f %10.2f %12.2f %+10.2f%n",
                        h.getSymbol(), h.getQuantity(), h.getAvgCost(), price, value, pl);
            }
        }
        double total = user.totalValue(market);
        System.out.println("-----------------------------------------------------------");
        System.out.printf("Cash:              $%,.2f%n", user.getCash());
        System.out.printf("Stocks value:      $%,.2f%n", user.holdingsValue(market));
        System.out.printf("Total value:       $%,.2f%n", total);
        double realized = user.getRealizedProfit();
        System.out.printf("Realized profit:   %s$%,.2f%n", realized < 0 ? "-" : "+", Math.abs(realized));
        System.out.printf("Overall return:    %+.2f%%%n",
                (total - user.getStartingCash()) / user.getStartingCash() * 100.0);
    }

    private static void showTransactions() {
        List<Transaction> list = user.getTransactions();
        if (list.isEmpty()) {
            System.out.println("No transactions yet.");
            return;
        }
        System.out.println("\n---------------- TRANSACTION HISTORY ----------------");
        System.out.printf("%-4s %-5s %-6s %5s %10s %12s%n", "Day", "Type", "Symbol", "Qty", "Price", "Total");
        for (Transaction t : list) {
            System.out.printf("%-4d %-5s %-6s %5d %10.2f %12.2f%n",
                    t.day(), t.type(), t.symbol(), t.quantity(), t.price(), t.total());
        }
    }

        private static void showPerformance() {
        List<User.Snapshot> snaps = user.getSnapshots();
        if (snaps.isEmpty()) {
            System.out.println("No performance data yet.");
            return;
        }
        // Bars are centred on the starting value: 15 # = break-even, more = profit, fewer = loss.
        double maxMove = 1.0;
        for (User.Snapshot s : snaps) {
            double r = (s.value() - user.getStartingCash()) / user.getStartingCash() * 100.0;
            maxMove = Math.max(maxMove, Math.abs(r));
        }
        System.out.println("\n------------- PORTFOLIO PERFORMANCE -------------");
        System.out.printf("%-4s %12s %9s  %s%n", "Day", "Value", "Return", "Chart (15 # = start)");
        for (User.Snapshot s : snaps) {
            double ret = (s.value() - user.getStartingCash()) / user.getStartingCash() * 100.0;
            int bar = Math.max(1, Math.min(30, (int) Math.round(15 + ret / maxMove * 14)));
            System.out.printf("%-4d %12.2f %+8.2f%%  %s%n", s.day(), s.value(), ret, "#".repeat(bar));
        }
    }

    private static void advanceDay() {
        market.simulateDay();
        day++;
        user.recordSnapshot(day, market);
        saveQuietly();
        System.out.println("Day " + day + " begins. Prices have moved.");
        showMarket();
    }

    private static void saveQuietly() {
        try {
            store.save(user, market, day);
        } catch (IOException e) {
            System.out.println("Warning: could not save portfolio: " + e.getMessage());
        }
    }
}
