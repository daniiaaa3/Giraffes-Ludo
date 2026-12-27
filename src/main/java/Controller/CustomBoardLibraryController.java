package Controller;

import java.io.IOException;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

import Model.CustomBoardDefinition;
import Model.CustomBoardRepository;
import Model.GameDifficulty;

/**
 * Manages the custom board library and its filters.
 *
 * MVC Component: Controller
 * Feature: Custom Board Studio
 */
public final class CustomBoardLibraryController {

    private final CustomBoardRepository repository;

    private CustomBoardRepository.Catalog catalog =
            new CustomBoardRepository.Catalog(
                    List.of(), List.of());

    private String searchText = "";

    private GameDifficulty difficultyFilter;

    public CustomBoardLibraryController(
            CustomBoardRepository repository) {

        this.repository =
                Objects.requireNonNull(repository);
    }

    /**
     * Reloads the saved boards.
     *
     * If loading fails, the previous catalog is retained.
     */
    public void reload() throws IOException {

        catalog = repository.list();
    }

    public List<CustomBoardDefinition> getAllBoards() {

        return catalog.boards();
    }

    public List<String> getUnreadableFiles() {

        return catalog.unreadableFiles();
    }

    public void setSearchText(String searchText) {

        this.searchText = Objects.requireNonNull(searchText)
                .strip()
                .toLowerCase(Locale.ROOT);
    }

    public String getSearchText() {

        return searchText;
    }

    /**
     * A null difficulty represents all difficulties.
     */
    public void setDifficultyFilter(
            GameDifficulty difficulty) {

        difficultyFilter = difficulty;
    }

    public GameDifficulty getDifficultyFilter() {

        return difficultyFilter;
    }

    public void resetFilters() {

        searchText = "";

        difficultyFilter = null;
    }

    /**
     * Combines the name and difficulty filters while
     * preserving the repository's original ordering.
     */
    public List<CustomBoardDefinition> getVisibleBoards() {

        return catalog.boards()
                .stream()

                .filter(board ->

                        difficultyFilter == null

                        || board.difficulty()
                                == difficultyFilter)

                .filter(board ->

                        board.name()
                                .toLowerCase(Locale.ROOT)
                                .contains(searchText))

                .toList();
    }

    public int getTotalCount() {

        return catalog.boards().size();
    }

    public int getVisibleCount() {

        return getVisibleBoards().size();
    }
}