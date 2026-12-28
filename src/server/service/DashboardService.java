package server.service;

import java.util.List;
import java.util.Map;

import server.dao.DashboardDao;
import server.db.DatabaseConnection;

public class DashboardService {
    private final DatabaseConnection db;
    private final DashboardDao dashboardDao;

    public DashboardService(DatabaseConnection db, DashboardDao dashboardDao) {
        this.db = db;
        this.dashboardDao = dashboardDao;
    }

    public Map<String, Object> getSummary() {
        return db.execute(dashboardDao::getSummary);
    }

    public List<Map<String, Object>> getOverdueInvoices() {
        return db.execute(dashboardDao::getOverdueInvoices);
    }
}
