package io.pillopl.library.lending.book.new_model.infrastructure;

import io.pillopl.library.catalogue.BookId;
import io.pillopl.library.commons.aggregates.AggregateRootIsStale;
import io.pillopl.library.lending.book.new_model.AvailableState;
import io.pillopl.library.lending.book.new_model.Book;
import io.pillopl.library.lending.book.new_model.BookRepository;
import io.pillopl.library.lending.book.new_model.BookState;
import io.pillopl.library.lending.book.new_model.CheckedOutState;
import io.pillopl.library.lending.book.new_model.OnHoldState;
import io.vavr.control.Option;
import io.vavr.control.Try;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import org.springframework.jdbc.core.BeanPropertyRowMapper;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.Instant;
import java.util.UUID;

import static io.pillopl.library.lending.book.new_model.infrastructure.NewModelBookDatabaseEntity.BookStateType.*;
import static io.vavr.control.Option.none;
import static io.vavr.control.Option.of;

@AllArgsConstructor(access = AccessLevel.PACKAGE)
class NewModelBookDatabaseRepository implements BookRepository {

    private final JdbcTemplate jdbcTemplate;

    @Override
    public Option<Book> findBy(BookId bookId) {
        return findEntityById(bookId)
                .map(NewModelBookDatabaseEntity::toDomainModel);
    }

    private Option<NewModelBookDatabaseEntity> findEntityById(BookId bookId) {
        return Try
                .ofSupplier(() -> of(jdbcTemplate.queryForObject(
                        "SELECT b.* FROM new_model_book_database_entity b WHERE b.book_id = ?",
                        new BeanPropertyRowMapper<>(NewModelBookDatabaseEntity.class),
                        bookId.getBookId())))
                .getOrElse(none());
    }

    @Override
    public void save(Book book) {
        findEntityById(book.getBookId())
                .map(entity -> updateOptimistically(book))
                .onEmpty(() -> insertNew(book));
    }

    private int updateOptimistically(Book book) {
        int result = update(book);
        if (result == 0) {
            throw new AggregateRootIsStale("Someone has updated book in the meantime, book: " + book.getBookId());
        }
        return result;
    }

    private int update(Book book) {
        BookState state = book.getState();
        if (state instanceof AvailableState) {
            return jdbcTemplate.update(
                    "UPDATE new_model_book_database_entity b SET b.book_state = ?, b.available_at_branch = ?, " +
                            "b.on_hold_at_branch = NULL, b.on_hold_by_patron = NULL, b.on_hold_till = NULL, " +
                            "b.checked_out_at_branch = NULL, b.checked_out_by_patron = NULL, b.version = ? " +
                            "WHERE book_id = ? AND version = ?",
                    AVAILABLE.toString(),
                    state.getCurrentBranch().getLibraryBranchId(),
                    book.getVersion().getVersion(),
                    book.getBookId().getBookId(),
                    book.getVersion().getVersion() - 1);
        } else if (state instanceof OnHoldState) {
            OnHoldState onHold = (OnHoldState) state;
            return jdbcTemplate.update(
                    "UPDATE new_model_book_database_entity b SET b.book_state = ?, b.on_hold_at_branch = ?, " +
                            "b.on_hold_by_patron = ?, b.on_hold_till = ?, " +
                            "b.available_at_branch = NULL, b.checked_out_at_branch = NULL, b.checked_out_by_patron = NULL, " +
                            "b.version = ? WHERE book_id = ? AND version = ?",
                    ON_HOLD.toString(),
                    onHold.getHoldPlacedAt().getLibraryBranchId(),
                    onHold.getByPatron().getPatronId(),
                    onHold.getHoldTill(),
                    book.getVersion().getVersion(),
                    book.getBookId().getBookId(),
                    book.getVersion().getVersion() - 1);
        } else if (state instanceof CheckedOutState) {
            CheckedOutState checkedOut = (CheckedOutState) state;
            return jdbcTemplate.update(
                    "UPDATE new_model_book_database_entity b SET b.book_state = ?, b.checked_out_at_branch = ?, " +
                            "b.checked_out_by_patron = ?, " +
                            "b.available_at_branch = NULL, b.on_hold_at_branch = NULL, b.on_hold_by_patron = NULL, b.on_hold_till = NULL, " +
                            "b.version = ? WHERE book_id = ? AND version = ?",
                    CHECKED_OUT.toString(),
                    checkedOut.getCheckedOutAt().getLibraryBranchId(),
                    checkedOut.getByPatron().getPatronId(),
                    book.getVersion().getVersion(),
                    book.getBookId().getBookId(),
                    book.getVersion().getVersion() - 1);
        }
        throw new IllegalStateException("Unknown book state: " + state.getStateName());
    }

    private void insertNew(Book book) {
        NewModelBookDatabaseEntity entity = NewModelBookDatabaseEntity.fromDomainModel(book);
        jdbcTemplate.update(
                "INSERT INTO new_model_book_database_entity " +
                        "(id, book_id, book_type, book_state, available_at_branch, " +
                        "on_hold_at_branch, on_hold_by_patron, on_hold_till, " +
                        "checked_out_at_branch, checked_out_by_patron, version) " +
                        "VALUES (new_model_book_database_entity_seq.nextval, ?, ?, ?, ?, ?, ?, ?, ?, ?, 0)",
                entity.getBook_id(),
                entity.getBook_type().toString(),
                entity.getBook_state().toString(),
                entity.getAvailable_at_branch(),
                entity.getOn_hold_at_branch(),
                entity.getOn_hold_by_patron(),
                entity.getOn_hold_till(),
                entity.getChecked_out_at_branch(),
                entity.getChecked_out_by_patron());
    }
}
