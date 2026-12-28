package client.ui.common;

import java.awt.Component;
import java.awt.Cursor;
import java.util.concurrent.Callable;
import java.util.function.Consumer;
import javax.swing.SwingWorker;

public final class AsyncTask {
    private AsyncTask() {
    }

    // Chỉ tải dữ liệu khi CardLayout hiện màn hình này.
    public static void onShow(Component panel, Runnable load) {
        panel.addHierarchyListener(event -> {
            if ((event.getChangeFlags() & java.awt.event.HierarchyEvent.SHOWING_CHANGED) != 0
                    && panel.isShowing()) {
                load.run();
            }
        });
    }

    public static <T> void run(
            Component parent,
            Callable<T> backgroundTask,
            Consumer<T> onSuccess,
            Consumer<Exception> onError) {
        if (parent != null) {
            parent.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        }

        SwingWorker<T, Void> worker = new SwingWorker<T, Void>() {
            private Exception error;

            @Override
            protected T doInBackground() {
                try {
                    return backgroundTask.call();
                } catch (Exception e) {
                    this.error = e;
                    return null;
                }
            }

            @Override
            protected void done() {
                if (parent != null) {
                    parent.setCursor(Cursor.getDefaultCursor());
                }

                if (error != null) {
                    if (onError != null) {
                        onError.accept(error);
                    } else {
                        DialogUtil.showError(parent, error.getMessage());
                    }
                    return;
                }

                try {
                    T result = get();
                    if (onSuccess != null) {
                        onSuccess.accept(result);
                    }
                } catch (Exception e) {
                    if (onError != null) {
                        onError.accept(e);
                    } else {
                        DialogUtil.showError(parent, e.getMessage());
                    }
                }
            }
        };

        worker.execute();
    }
}
