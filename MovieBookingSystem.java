import java.util.*;

enum SeatType {
    SILVER, GOLD, PLATINUM
}

enum SeatStatus {
    AVAILABLE, LOCKED, BOOKED
}

enum BookingStatus {
    PENDING, CONFIRMED, CANCELLED
}

class Movie {
    int id;
    String name;

    Movie(int id, String name) {
        this.id = id;
        this.name = name;
    }
}

class Seat {
    int id;
    int row;
    int col;
    SeatType type;

    Seat(int id, int row, int col, SeatType type) {
        this.id = id;
        this.row = row;
        this.col = col;
        this.type = type;
    }
}

class Screen {
    int id;
    List<Seat> seats;

    Screen(int id, List<Seat> seats) {
        this.id = id;
        this.seats = seats;
    }
}

class Theatre {
    int id;
    String name;
    String city;
    List<Screen> screens;

    Theatre(int id, String name, String city, List<Screen> screens) {
        this.id = id;
        this.name = name;
        this.city = city;
        this.screens = screens;
    }
}

class ShowSeat {
    Seat seat;
    double price;
    SeatStatus status;
    User lockedBy;

    ShowSeat(Seat seat, double price) {
        this.seat = seat;
        this.price = price;
        this.status = SeatStatus.AVAILABLE;
    }
}

class Show {
    int id;
    Movie movie;
    Screen screen;
    Map<Integer, ShowSeat> showSeats = new HashMap<>();

    Show(int id, Movie movie, Screen screen) {
        this.id = id;
        this.movie = movie;
        this.screen = screen;

        for (Seat seat : screen.seats) {
            double price = switch (seat.type) {
                case SILVER -> 150;
                case GOLD -> 250;
                case PLATINUM -> 400;
            };

            showSeats.put(seat.id, new ShowSeat(seat, price));
        }
    }
}

class User {
    int id;
    String name;

    User(int id, String name) {
        this.id = id;
        this.name = name;
    }
}

class Booking {
    String id;
    User user;
    Show show;
    List<ShowSeat> seats;
    BookingStatus status;
    double totalAmount;

    Booking(User user, Show show, List<ShowSeat> seats) {
        this.id = UUID.randomUUID().toString();
        this.user = user;
        this.show = show;
        this.seats = seats;
        this.status = BookingStatus.PENDING;

        this.totalAmount = 0;
        for (ShowSeat seat : seats) {
            this.totalAmount += seat.price;
        }
    }
}

class BookingService {

    // Step 1: Lock seats
    public Booking createBooking(User user, Show show, List<Integer> seatIds) {

        List<ShowSeat> lockedSeats = new ArrayList<>();

        try {

            for (int seatId : seatIds) {
                ShowSeat showSeat = show.showSeats.get(seatId);

                if (showSeat == null) {
                    throw new RuntimeException("Invalid seat id: " + seatId);
                }

                synchronized (showSeat) {

                    if (showSeat.status != SeatStatus.AVAILABLE) {
                        throw new RuntimeException("Seat not available: " + seatId);
                    }

                    showSeat.status = SeatStatus.LOCKED;
                    showSeat.lockedBy = user;

                    lockedSeats.add(showSeat);
                }
            }

            System.out.println("Seats locked successfully");
            return new Booking(user, show, lockedSeats);

        } catch (Exception e) {

            // rollback if any seat fails
            for (ShowSeat seat : lockedSeats) {
                synchronized (seat) {
                    seat.status = SeatStatus.AVAILABLE;
                    seat.lockedBy = null;
                }
            }

            throw e;
        }
    }

    // Step 2: Confirm after payment
    public void confirmBooking(Booking booking) {

        if (booking.status != BookingStatus.PENDING) {
            throw new RuntimeException("Booking already processed");
        }

        for (ShowSeat seat : booking.seats) {

            synchronized (seat) {

                if (seat.status != SeatStatus.LOCKED ||
                        seat.lockedBy != booking.user) {
                    throw new RuntimeException("Seat lock expired or invalid");
                }

                seat.status = SeatStatus.BOOKED;
                seat.lockedBy = null;
            }
        }

        booking.status = BookingStatus.CONFIRMED;

        System.out.println("Booking Confirmed!");
        System.out.println("Booking ID: " + booking.id);
        System.out.println("Total Amount: " + booking.totalAmount);
    }

    public void cancelBooking(Booking booking) {

        if (booking.status != BookingStatus.CONFIRMED) {
            throw new RuntimeException("Only confirmed bookings can be cancelled");
        }

        for (ShowSeat seat : booking.seats) {
            synchronized (seat) {
                seat.status = SeatStatus.AVAILABLE;
                seat.lockedBy = null;
            }
        }

        booking.status = BookingStatus.CANCELLED;

        System.out.println("Booking Cancelled. Refund = " + booking.totalAmount);
    }
}

public class MovieBookingSystem {

    public static void main(String[] args) {

        Movie movie = new Movie(1, "Avengers");

        List<Seat> seats = new ArrayList<>();
        for (int i = 1; i <= 10; i++) {
            seats.add(new Seat(i, 1, i, SeatType.GOLD));
        }

        Screen screen = new Screen(1, seats);
        Theatre theatre = new Theatre(1, "PVR", "Bangalore", List.of(screen));

        Show show = new Show(1, movie, screen);

        User user1 = new User(1, "Kavya");
        User user2 = new User(2, "Rahul");

        BookingService bookingService = new BookingService();

        Booking booking1 = bookingService.createBooking(user1, show, List.of(1, 2));

        try {
            Booking booking2 = bookingService.createBooking(user2, show, List.of(2, 3));
        } catch (Exception e) {
            System.out.println(e.getMessage()); // Seat 2 already locked
        }

        bookingService.confirmBooking(booking1);

        bookingService.cancelBooking(booking1);
    }
}