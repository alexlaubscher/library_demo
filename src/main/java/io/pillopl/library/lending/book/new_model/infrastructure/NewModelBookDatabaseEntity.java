package io.pillopl.library.lending.book.new_model.infrastructure;

import io.pillopl.library.catalogue.BookId;
import io.pillopl.library.catalogue.BookType;
import io.pillopl.library.commons.aggregates.Version;
import io.pillopl.library.lending.book.new_model.AvailableState;
import io.pillopl.library.lending.book.new_model.Book;
import io.pillopl.library.lending.book.new_model.BookState;
import io.pillopl.library.lending.book.new_model.CheckedOutState;
import io.pillopl.library.lending.book.new_model.OnHoldState;
import io.pillopl.library.lending.librarybranch.model.LibraryBranchId;
import io.pillopl.library.lending.patron.model.PatronId;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.UUID;

@NoArgsConstructor
@Data
class NewModelBookDatabaseEntity {

    enum BookStateType {
        AVAILABLE, ON_HOLD, CHECKED_OUT
    }

    UUID book_id;
    BookType book_type;
    BookStateType book_state;
    UUID available_at_branch;
    UUID on_hold_at_branch;
    UUID on_hold_by_patron;
    Instant on_hold_till;
    UUID checked_out_at_branch;
    UUID checked_out_by_patron;
    int version;

    Book toDomainModel() {
        switch (book_state) {
            case ON_HOLD:
                return Book.reconstituteOnHold(
                        new BookId(book_id),
                        book_type,
                        new LibraryBranchId(on_hold_at_branch),
                        new PatronId(on_hold_by_patron),
                        on_hold_till,
                        new Version(version));
            case CHECKED_OUT:
                return Book.reconstituteCheckedOut(
                        new BookId(book_id),
                        book_type,
                        new LibraryBranchId(checked_out_at_branch),
                        new PatronId(checked_out_by_patron),
                        new Version(version));
            default:
                return new Book(
                        new BookId(book_id),
                        book_type,
                        new LibraryBranchId(available_at_branch),
                        new Version(version));
        }
    }

    static NewModelBookDatabaseEntity fromDomainModel(Book book) {
        NewModelBookDatabaseEntity entity = new NewModelBookDatabaseEntity();
        entity.book_id = book.getBookId().getBookId();
        entity.book_type = book.getBookType();
        entity.version = book.getVersion().getVersion();

        BookState state = book.getState();
        if (state instanceof AvailableState) {
            entity.book_state = BookStateType.AVAILABLE;
            entity.available_at_branch = state.getCurrentBranch().getLibraryBranchId();
        } else if (state instanceof OnHoldState) {
            OnHoldState onHold = (OnHoldState) state;
            entity.book_state = BookStateType.ON_HOLD;
            entity.on_hold_at_branch = onHold.getHoldPlacedAt().getLibraryBranchId();
            entity.on_hold_by_patron = onHold.getByPatron().getPatronId();
            entity.on_hold_till = onHold.getHoldTill();
        } else if (state instanceof CheckedOutState) {
            CheckedOutState checkedOut = (CheckedOutState) state;
            entity.book_state = BookStateType.CHECKED_OUT;
            entity.checked_out_at_branch = checkedOut.getCheckedOutAt().getLibraryBranchId();
            entity.checked_out_by_patron = checkedOut.getByPatron().getPatronId();
        }
        return entity;
    }
}
