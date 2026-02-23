import java.io.*;
import java.util.*;
import java.time.*;
import java.time.temporal.ChronoUnit;

abstract class Account {
    protected int accNumber;
    protected String name;
    protected int pin;
    protected double balance;
    protected boolean approved = false;
    protected boolean verified = false;

    protected LocalDate lastInterestDate = LocalDate.now();
    protected double accumulatedInterest = 0;

    protected List<String> transactions = new ArrayList<>();

    public Account(int accNumber, String name, int pin) {
        this.accNumber = accNumber;
        this.name = name;
        this.pin = pin;
        this.balance = 0;
    }

    public int getAccNumber() {
        return accNumber;
    }

    public double getBalance() {
        return balance;
    }

    public boolean isApproved() {
        return approved;
    }

    public void setApproved(boolean val) {
        approved = val;
    }

    public boolean authenticate(int pin) {
        return this.pin == pin;
    }

    public void verifyOTP() {
        Random r = new Random();
        int otp = 1000 + r.nextInt(9000);
        System.out.println("OTP: " + otp);
        Scanner sc = new Scanner(System.in);
        System.out.print("Enter OTP: ");
        int entered = sc.nextInt();
        verified = (entered == otp);
        if (!verified)
            System.out.println("OTP Failed!");
    }

    public void deposit(double amt) {
        if (amt <= 0)
            return;
        balance += amt;
        transactions.add("Deposited: " + amt);
        System.out.println("Deposit successful.");
    }

    public void showTransactions() {
        for (String t : transactions)
            System.out.println(t);
    }

    public abstract boolean withdraw(double amt);

    public abstract void updateInterest();

    public String toFileString() {
        return accNumber + "," +
                (this instanceof SavingsAccount ? "Savings" : "Current") + "," +
                name + "," +
                pin + "," +
                balance + "," +
                approved + "," +
                lastInterestDate + "," +
                accumulatedInterest;
    }

    public String toString() {
        return accNumber + " | " + name + " | Balance: " + balance;
    }

    public double getAccumulatedInterest() {
        updateInterest(); // make sure it updates daily interest first
        return accumulatedInterest;
    }
}

class SavingsAccount extends Account {
    private final double MIN_BAL = 500;
    private final double ANNUAL_RATE = 0.04;

    public SavingsAccount(int accNumber, String name, int pin) {
        super(accNumber, name, pin);
    }

    public boolean withdraw(double amt) {
        if (balance - amt < MIN_BAL) {
            System.out.println("Minimum balance 500 required!");
            return false;
        }
        balance -= amt;
        transactions.add("Withdrawn: " + amt);
        System.out.println("Withdraw successful.");
        return true;
    }

    public void updateInterest() {
        LocalDate today = LocalDate.now();
        long days = ChronoUnit.DAYS.between(lastInterestDate, today);

        if (days > 0) {
            double dailyRate = ANNUAL_RATE / 365;

            for (int i = 0; i < days; i++) {
                accumulatedInterest += balance * dailyRate;
            }

            lastInterestDate = today;
        }

        if (today.getDayOfMonth() == today.lengthOfMonth()) {
            balance += accumulatedInterest;
            transactions.add("Monthly Interest Added: " + accumulatedInterest);
            accumulatedInterest = 0;
        }
    }
}

class CurrentAccount extends Account {
    private final double OVERDRAFT = -1000;

    public CurrentAccount(int accNumber, String name, int pin) {
        super(accNumber, name, pin);
    }

    public boolean withdraw(double amt) {
        if (balance - amt < OVERDRAFT) {
            System.out.println("Overdraft limit reached!");
            return false;
        }
        balance -= amt;
        transactions.add("Withdrawn: " + amt);
        System.out.println("Withdraw successful.");
        return true;
    }

    public void updateInterest() {
        // No interest for current account
    }
}

class Bank {
    private Map<Integer, Account> accounts = new HashMap<>();
    private int nextAcc = 1001;
    private final String FILE = "bankdata.txt";

    private final String ADMIN_USER = "admin";
    private final String ADMIN_PASS = "admin123";

    public Bank() {
        load();
    }

    public boolean adminLogin(String u, String p) {
        return u.equals(ADMIN_USER) && p.equals(ADMIN_PASS);
    }

    public void createAccount(String type, String name, int pin) {
        Account acc;

        if (type.equalsIgnoreCase("savings"))
            acc = new SavingsAccount(nextAcc++, name, pin);
        else
            acc = new CurrentAccount(nextAcc++, name, pin);

        accounts.put(acc.getAccNumber(), acc);
        save();

        System.out.println("Account created!");
        System.out.println("Account Number: " + acc.getAccNumber());
        System.out.println("Waiting for admin approval.");
    }

    public void approveAccount(int accNo) {
        Account acc = accounts.get(accNo);
        if (acc != null) {
            acc.setApproved(true);
            save();
            System.out.println("Account approved.");
        } else
            System.out.println("Account not found.");
    }

    public Account userLogin(int accNo, int pin) {
        Account acc = accounts.get(accNo);

        if (acc == null)
            return null;
        if (!acc.isApproved())
            return null;
        if (!acc.authenticate(pin))
            return null;

        acc.verifyOTP();
        if (!acc.verified)
            return null;

        acc.updateInterest(); // auto update interest
        save();

        return acc;
    }

    public void transfer(Account from, int toAccNo, double amt) {
        Account to = accounts.get(toAccNo);
        if (to == null)
            return;

        if (from.withdraw(amt)) {
            to.deposit(amt);
            from.transactions.add("Transferred to " + toAccNo + ": " + amt);
            save();
        }
    }

    public void displayAll() {
        for (Account acc : accounts.values())
            System.out.println(acc);
    }

    private void save() {
        try (PrintWriter pw = new PrintWriter(new FileWriter(FILE))) {
            for (Account acc : accounts.values())
                pw.println(acc.toFileString());
        } catch (Exception e) {
            System.out.println("Error saving file.");
        }
    }

    private void load() {
        try (BufferedReader br = new BufferedReader(new FileReader(FILE))) {
            String line;

            while ((line = br.readLine()) != null) {
                String[] d = line.split(",");

                int accNo = Integer.parseInt(d[0]);
                String type = d[1];
                String name = d[2];
                int pin = Integer.parseInt(d[3]);
                double bal = Double.parseDouble(d[4]);
                boolean approved = Boolean.parseBoolean(d[5]);
                LocalDate lastDate = LocalDate.parse(d[6]);
                double accInterest = Double.parseDouble(d[7]);

                Account acc;

                if (type.equals("Savings"))
                    acc = new SavingsAccount(accNo, name, pin);
                else
                    acc = new CurrentAccount(accNo, name, pin);

                acc.balance = bal;
                acc.approved = approved;
                acc.lastInterestDate = lastDate;
                acc.accumulatedInterest = accInterest;

                accounts.put(accNo, acc);

                if (accNo >= nextAcc)
                    nextAcc = accNo + 1;
            }

        } catch (Exception e) {
            System.out.println("No previous data found.");
        }
    }
}

public class Main {
    public static void main(String[] args) {
        Scanner sc = new Scanner(System.in);
        Bank bank = new Bank();

        while (true) {
            System.out.println("\n1.Create Account");
            System.out.println("2.Admin Login");
            System.out.println("3.User Login");
            System.out.println("4.Exit");

            int ch = sc.nextInt();

            switch (ch) {
                case 1:
                    sc.nextLine();
                    System.out.print("Name: ");
                    String name = sc.nextLine();
                    System.out.print("Type (savings/current): ");
                    String type = sc.nextLine();
                    System.out.print("Set PIN: ");
                    int pin = sc.nextInt();
                    bank.createAccount(type, name, pin);
                    break;

                case 2:
                    sc.nextLine();
                    System.out.print("Admin Username: ");
                    String u = sc.nextLine();
                    System.out.print("Admin Password: ");
                    String p = sc.nextLine();

                    if (bank.adminLogin(u, p)) {
                        while (true) {
                            System.out.println("\n1.Approve");
                            System.out.println("2.Display All");
                            System.out.println("3.Logout");

                            int a = sc.nextInt();

                            if (a == 1) {
                                System.out.print("Account No: ");
                                bank.approveAccount(sc.nextInt());
                            } else if (a == 2) {
                                bank.displayAll();
                            } else
                                break;
                        }
                    }
                    break;

                case 3:
                    System.out.print("Account No: ");
                    int accNo = sc.nextInt();
                    System.out.print("PIN: ");
                    int upin = sc.nextInt();

                    Account acc = bank.userLogin(accNo, upin);

                    if (acc != null) {
                        while (true) {
                            System.out.println("\n1.Deposit");
                            System.out.println("2.Withdraw");
                            System.out.println("3.Transfer");
                            System.out.println("4.View Account");
                            System.out.println("5.Transactions");
                            System.out.println("6.interest");
                            System.out.println("7.Logout");

                            int uchoice = sc.nextInt();

                            if (uchoice == 1) {
                                System.out.print("Amount: ");
                                acc.deposit(sc.nextDouble());
                                bank.transfer(acc, acc.getAccNumber(), 0); // force save
                            } else if (uchoice == 2) {
                                System.out.print("Amount: ");
                                acc.withdraw(sc.nextDouble());
                            } else if (uchoice == 3) {
                                System.out.print("To Acc No: ");
                                int to = sc.nextInt();
                                System.out.print("Amount: ");
                                bank.transfer(acc, to, sc.nextDouble());
                            } else if (uchoice == 4) {
                                System.out.println(acc);
                            } else if (uchoice == 5) {
                                acc.showTransactions();
                            } else if (uchoice == 6) {
                                System.out.println("Accumulated Interest: " + acc.getAccumulatedInterest());
                            } else
                                break;
                        }
                    }
                    break;

                case 4:
                    System.exit(0);
            }
        }
    }
}