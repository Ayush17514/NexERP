import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom';
import { AuthProvider, useAuth } from './context/AuthContext';
import { ToastProvider } from './context/ToastContext';
import { ErrorBoundary } from './components/ErrorBoundary';
import { Layout } from './components/Layout';
import { ModuleGuard } from './components/ModuleGuard';
import { LandingPage } from './pages/LandingPage';
import { LoginPage } from './pages/LoginPage';
import { RegisterPage } from './pages/RegisterPage';
import { DashboardPage } from './pages/DashboardPage';
import { UsersPage } from './pages/UsersPage';
import { RolesPage } from './pages/RolesPage';
import { InventoryPage } from './pages/InventoryPage';
import { WarehousesPage } from './pages/WarehousesPage';
import { ProcurementPage } from './pages/ProcurementPage';
import { SalesOrdersPage } from './pages/SalesOrdersPage';
import { InvoicesPage } from './pages/InvoicesPage';
import { AccountingPage } from './pages/AccountingPage';
import { CrmPage } from './pages/CrmPage';
import { HrPage } from './pages/HrPage';
import { AutomationPage } from './pages/AutomationPage';
import { AuditLogsPage } from './pages/AuditLogsPage';
import { ModulesPage } from './pages/ModulesPage';
import { ForgotPasswordPage } from './pages/ForgotPasswordPage';
import { ResetPasswordPage } from './pages/ResetPasswordPage';
import { VerifyEmailPage } from './pages/VerifyEmailPage';
import { LegalPage } from './pages/LegalPage';
import { DocsPage } from './pages/DocsPage';

function ProtectedRoutes() {
  const { user, loading } = useAuth();
  if (loading) {
    return (
      <div className="flex min-h-screen items-center justify-center text-sm text-slate-500">
        Loading workspace...
      </div>
    );
  }
  if (!user) return <Navigate to="/login" replace />;
  return <Layout />;
}

export function App() {
  return (
    <ErrorBoundary>
      <ToastProvider>
        <AuthProvider>
          <BrowserRouter>
            <Routes>
              <Route path="/" element={<LandingPage />} />
              <Route path="/login" element={<LoginPage />} />
              <Route path="/register" element={<RegisterPage />} />
              <Route path="/forgot-password" element={<ForgotPasswordPage />} />
              <Route path="/reset-password" element={<ResetPasswordPage />} />
              <Route path="/verify-email" element={<VerifyEmailPage />} />
              <Route path="/terms" element={<LegalPage type="terms" />} />
              <Route path="/privacy" element={<LegalPage type="privacy" />} />
              <Route path="/refund" element={<LegalPage type="refund" />} />
              <Route path="/docs" element={<DocsPage />} />
              <Route path="/app" element={<ProtectedRoutes />}>
                <Route index element={<DashboardPage />} />
                <Route path="inventory" element={<ModuleGuard moduleCode="INVENTORY" moduleName="Inventory"><InventoryPage /></ModuleGuard>} />
                <Route path="warehouses" element={<ModuleGuard moduleCode="WAREHOUSES" moduleName="Multi-Warehouse"><WarehousesPage /></ModuleGuard>} />
                <Route path="procurement" element={<ModuleGuard moduleCode="PROCUREMENT" moduleName="Procurement & GRN"><ProcurementPage /></ModuleGuard>} />
                <Route path="sales" element={<ModuleGuard moduleCode="SALES" moduleName="Sales & Orders"><SalesOrdersPage /></ModuleGuard>} />
                <Route path="invoices" element={<ModuleGuard moduleCode="INVOICING" moduleName="Invoicing & Billing"><InvoicesPage /></ModuleGuard>} />
                <Route path="accounting" element={<ModuleGuard moduleCode="ACCOUNTING" moduleName="Accounting & GL"><AccountingPage /></ModuleGuard>} />
                <Route path="crm" element={<ModuleGuard moduleCode="CRM" moduleName="CRM & Pipeline"><CrmPage /></ModuleGuard>} />
                <Route path="hr" element={<ModuleGuard moduleCode="HR" moduleName="HR & Attendance"><HrPage /></ModuleGuard>} />
                <Route path="automation" element={<AutomationPage />} />
                <Route path="users" element={<UsersPage />} />
                <Route path="roles" element={<RolesPage />} />
                <Route path="audit-logs" element={<ModuleGuard moduleCode="AUDIT" moduleName="Audit & Compliance"><AuditLogsPage /></ModuleGuard>} />
                <Route path="modules" element={<ModulesPage />} />
              </Route>
              <Route path="*" element={<Navigate to="/" replace />} />
            </Routes>
          </BrowserRouter>
        </AuthProvider>
      </ToastProvider>
    </ErrorBoundary>
  );
}
export default App;
