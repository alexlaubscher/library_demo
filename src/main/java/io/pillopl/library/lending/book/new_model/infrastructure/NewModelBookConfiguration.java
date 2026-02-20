package io.pillopl.library.lending.book.new_model.infrastructure;

import io.pillopl.library.commons.events.DomainEvents;
import io.pillopl.library.lending.book.new_model.BookRepository;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;

@Configuration
public class NewModelBookConfiguration {

    @Bean
    BookRepository newModelBookDatabaseRepository(JdbcTemplate jdbcTemplate) {
        return new NewModelBookDatabaseRepository(jdbcTemplate);
    }

    @Bean
    NewModelBookEventsHandler newModelBookEventsHandler(BookRepository newModelBookDatabaseRepository, DomainEvents domainEvents) {
        return new NewModelBookEventsHandler(newModelBookDatabaseRepository, domainEvents);
    }
}
