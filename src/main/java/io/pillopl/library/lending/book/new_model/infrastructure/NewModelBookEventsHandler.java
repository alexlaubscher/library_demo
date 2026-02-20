package io.pillopl.library.lending.book.new_model.infrastructure;

import io.pillopl.library.catalogue.BookId;
import io.pillopl.library.commons.events.DomainEvents;
import io.pillopl.library.lending.book.new_model.Book;
import io.pillopl.library.lending.book.new_model.BookDuplicateHoldFound;
import io.pillopl.library.lending.book.new_model.BookRepository;
import io.pillopl.library.lending.book.new_model.OnHoldState;
import io.pillopl.library.lending.patron.model.PatronEvent.BookPlacedOnHold;
import io.pillopl.library.lending.patron.model.PatronId;
import lombok.AllArgsConstructor;
import org.springframework.context.event.EventListener;

import java.time.Instant;

@AllArgsConstructor
class NewModelBookEventsHandler {

    private final BookRepository bookRepository;
    private final DomainEvents domainEvents;

    @EventListener
    void handle(BookPlacedOnHold bookPlacedOnHold) {
        bookRepository.findBy(new BookId(bookPlacedOnHold.getBookId()))
                .peek(book -> detectDuplicateHold(book, bookPlacedOnHold));
    }

    private void detectDuplicateHold(Book book, BookPlacedOnHold bookPlacedOnHold) {
        if (book.getState() instanceof OnHoldState) {
            OnHoldState onHold = (OnHoldState) book.getState();
            PatronId existingPatron = onHold.getByPatron();
            PatronId newPatron = new PatronId(bookPlacedOnHold.getPatronId());
            if (!existingPatron.equals(newPatron)) {
                domainEvents.publish(
                        new BookDuplicateHoldFound(
                                Instant.now(),
                                existingPatron.getPatronId(),
                                bookPlacedOnHold.getPatronId(),
                                bookPlacedOnHold.getLibraryBranchId(),
                                bookPlacedOnHold.getBookId()));
            }
        }
    }
}
