package recentprojectgroups;

import com.intellij.ide.RecentProjectListActionProvider;
import com.intellij.openapi.actionSystem.AnAction;

import java.util.List;

final class RecentProjectActions {
    private RecentProjectActions() {
    }

    static List<AnAction> get() {
        return RecentProjectListActionProvider.getInstance().getActions(false, false);
    }
}
