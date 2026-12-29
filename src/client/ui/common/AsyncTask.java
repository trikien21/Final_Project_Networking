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
            // Chờ Server ở luồng riêng để cửa sổ vẫn nhận thao tác.
            @Override
            protected T doInBackground() throws Exception {
                return backgroundTask.call();
            }

            // Swing gọi hàm này trên luồng giao diện khi công việc kết thúc.
            @Override
            protected void done() {
                if (parent != null) {
                    parent.setCursor(Cursor.getDefaultCursor());
                }

                try {
                    T result = get();
                    if (onSuccess != null) {
                        onSuccess.accept(result);
                    }
                } catch (Exception e) {
                    // get() bọc lỗi từ luồng nền. Lấy lỗi gốc để hiện đúng thông báo.
                    if (e instanceof java.util.concurrent.ExecutionException && e.getCause() instanceof Exception cause) {
                        e = cause;
                    }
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
