package ro.ubb.map.repository;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Objects;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;
import ro.ubb.map.domain.Entity;
import ro.ubb.map.exception.RepositoryException;
import ro.ubb.map.exception.ValidationException;
import ro.ubb.map.validation.Validator;
import java.time.format.DateTimeParseException;

/** Template Method: common text-file persistence; subclasses only convert lines.
 * @param <ID> identifier type
 * @param <E> entity type
 */
public abstract class AbstractFileRepository<ID, E extends Entity<ID>>
        extends InMemoryRepository<ID, E> {
    private final Path path;
    private final Validator<E> validator;

    /** Sets dependencies without calling overridable subclass methods.
     * @param path relative file path
     * @param validator validation policy
     */
    protected AbstractFileRepository(Path path, Validator<E> validator) {
        this.path = Objects.requireNonNull(path, "Calea fisierului lipseste");
        this.validator = Objects.requireNonNull(validator, "Validator lipsa");
    }

    /** Loads file content after the concrete subclass has been initialized.
     * Missing files are treated as empty, and created only on first successful mutation.
     * @throws RepositoryException on a corrupted line or unreadable file
     */
    protected final void loadFromFile() {
        if (!Files.exists(path)) return;
        try (Stream<String> lines = Files.lines(path, StandardCharsets.UTF_8)) {
            List<String> content = lines.collect(Collectors.toList());
            IntStream.range(0, content.size()).forEach(index -> {
                String line = content.get(index);
                if (line.isBlank()) return;
                try {
                    E entity = extractEntity(line);
                    validator.validate(entity);
                    // super.save only fills RAM; it must not rewrite the file while loading.
                    if (super.save(entity) != null)
                        throw new RepositoryException("ID duplicat");
                } catch (IllegalArgumentException | DateTimeParseException |
                         ValidationException | RepositoryException ex) {
                    throw new RepositoryException("Fisier " + path + ", linia " + (index + 1)
                            + ": " + ex.getMessage(), ex);
                }
            });
        } catch (IOException | UncheckedIOException ex) {
            throw new RepositoryException("Nu se poate citi fisierul " + path, ex);
        }
    }

    /** Parses one semicolon-separated record; Template Method hook.
     * @param line unmodified text line
     * @return parsed entity
     * @throws RepositoryException if the record has an invalid field count
     */
    protected abstract E extractEntity(String line);

    /** Serializes one entity; Template Method hook.
     * @param entity entity to serialize
     * @return single text line without newline
     */
    protected abstract String createEntityAsString(E entity);

    private void persist() {
        Path target = path.toAbsolutePath();
        Path temporary = null;
        try {
            Files.createDirectories(target.getParent());
            temporary = Files.createTempFile(target.getParent(), "map-lab4-", ".tmp");
            List<String> lines = StreamSupport.stream(findAll().spliterator(), false)
                    .map(this::createEntityAsString)
                    .collect(Collectors.toList());
            Files.write(temporary, lines, StandardCharsets.UTF_8);
            try {
                Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE,
                        StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException ex) {
                Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException ex) {
            throw new RepositoryException("Nu se poate scrie fisierul " + path, ex);
        } finally {
            if (temporary != null) {
                try { Files.deleteIfExists(temporary); }
                catch (IOException cleanupError) {
                    System.err.println("Nu se poate sterge fisierul temporar: " + temporary);
                }
            }
        }
    }

    /** {@inheritDoc} */
    @Override public E save(E entity) {
        if (entity == null) throw new IllegalArgumentException("Entitatea nu poate fi null");
        validator.validate(entity);
        E existing = super.save(entity);
        if (existing == null) {
            try { persist(); }
            catch (RepositoryException ex) { super.delete(entity.getId()); throw ex; }
        }
        return existing;
    }

    /** {@inheritDoc} */
    @Override public E delete(ID id) {
        E removed = super.delete(id);
        if (removed != null) {
            try { persist(); }
            catch (RepositoryException ex) { super.save(removed); throw ex; }
        }
        return removed;
    }

    /** {@inheritDoc} */
    @Override public E update(E entity) {
        if (entity == null) throw new IllegalArgumentException("Entitatea nu poate fi null");
        validator.validate(entity);
        E previous = super.findOne(entity.getId());
        E failed = super.update(entity);
        if (failed == null) {
            try { persist(); }
            catch (RepositoryException ex) { super.update(previous); throw ex; }
        }
        return failed;
    }
}
