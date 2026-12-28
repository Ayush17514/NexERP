import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { AlertTriangle, ArrowRight, Boxes, FileText, ShoppingCart, Users } from 'lucide-react';
import { apiRequest } from '../api/client';
import { useAuth } from '../context/AuthContext';
import { formatMoney } from '../utils/currency';
import type { Invoice, LowStockAlert, Product, SalesOrder, UserRecord } from '../types';

export function DashboardPage() {
  const { hasPermission, hasModule, tenantName } = useAuth();
  const [productsCount, setProductsCount] = useState(0);
  const [usersCount, setUsersCount] = useState(0);
  const [ordersCount, setOrdersCount] = useState(0);
  const [openInvoicesAmount, setOpenInvoicesAmount] = useState(0);
  const [alerts, setAlerts] = useState<LowStockAlert[]>([]);

  useEffect(() => {
    if (hasModule('INVENTORY') && hasPermission('inventory.view')) {
      apiRequest<Product[]>('/api/v1/inventory/products').then((d) => setProductsCount(d.length)).catch(() => {});
      apiRequest<LowStockAlert[]>('/api/v1/inventory/stock/alerts/low-stock').then(setAlerts).catch(() => {});
    }
    if (hasPermission('users.view')) {
      apiRequest<UserRecord[]>('/api/v1/users').then((d) => setUsersCount(d.length)).catch(() => {});
    }
    if (hasModule('SALES') && hasPermission('sales.view')) {
      apiRequest<SalesOrder[]>('/api/v1/sales/orders').then((d) => setOrdersCount(d.length)).catch(() => {});
    }
    if (hasModule('INVOICING') && hasPermission('invoices.view')) {
      apiRequest<Invoice[]>('/api/v1/invoices')
        .then((list) => {
          const openTotal = list
            .filter((i) => i.status === 'ISSUED' || i.status === 'PARTIALLY_PAID')
            .reduce((sum, i) => sum + Number(i.balanceDue), 0);
          setOpenInvoicesAmount(openTotal);
        })
        .catch(() => {});
    }
  }, [hasPermission, hasModule]);

  const cards = [
    { label: 'Active Products', value: String(productsCount), note: 'Catalog SKUs', icon: Boxes },
    { label: 'Team Members', value: String(usersCount), note: 'Provisioned seats', icon: Users },
    { label: 'Sales Orders', value: String(ordersCount), note: 'Total recorded', icon: ShoppingCart },
    { label: 'Open Receivables', value: formatMoney(openInvoicesAmount), note: 'Issued & partial', icon: FileText },
  ];

  return (
    <div className="space-y-8">
      <div className="border-b border-[#E5E2DC] pb-5">
        <p className="font-mono text-[10.5px] uppercase tracking-[0.14em] text-[#0F4C3A]">
          Overview
        </p>
        <h1 className="mt-1.5 text-[1.75rem] font-semibold tracking-[-0.03em] text-[#111315]">
          Dashboard
        </h1>
        <p className="mt-1 text-[13.5px] text-[#6B7076]">
          Operational summary for {tenantName || 'your organization'}.
        </p>
      </div>

      {/* KPI Strip */}
      <div className="grid grid-cols-1 divide-y divide-[#E5E2DC] overflow-hidden rounded-lg border border-[#E5E2DC] bg-white sm:grid-cols-2 sm:divide-y-0 lg:grid-cols-4 lg:divide-x">
        {cards.map(({ label, value, note, icon: Icon }) => (
          <div key={label} className="p-5 sm:border-b sm:border-[#E5E2DC] lg:border-b-0">
            <div className="flex items-center justify-between">
              <span className="font-mono text-[10.5px] uppercase tracking-[0.1em] text-[#6B7076]">
                {label}
              </span>
              <span className="inline-flex h-7 w-7 items-center justify-center rounded-md border border-[#E5E2DC] bg-[#FAF9F6] text-[#0F4C3A]">
                <Icon className="h-3.5 w-3.5" />
              </span>
            </div>
            <div className="mt-3 font-mono text-[1.6rem] font-semibold tracking-[-0.03em] text-[#111315] tabular-nums">
              {value}
            </div>
            <div className="mt-1 text-[12px] text-[#6B7076]">{note}</div>
          </div>
        ))}
      </div>

      {/* Low-Stock Alerts Ledger Table */}
      <section className="overflow-hidden rounded-lg border border-[#E5E2DC] bg-white">
        <div className="flex flex-wrap items-center justify-between gap-3 border-b border-[#E5E2DC] bg-[#FAF9F6] px-5 py-4">
          <div className="flex items-center gap-2.5">
            <AlertTriangle className="h-4 w-4 text-[#8A4B08]" />
            <h2 className="text-[15.5px] font-semibold tracking-[-0.015em] text-[#111315]">
              Low-Stock Alerts
            </h2>
            <span className="rounded border border-[#E7D4B0] bg-[#FAF3E6] px-2 py-0.5 font-mono text-[10.5px] font-medium text-[#8A4B08] tabular-nums">
              {alerts.length}
            </span>
          </div>
          {hasPermission('inventory.view') && (
            <Link
              to="/app/inventory"
              className="inline-flex items-center gap-1.5 text-[12.5px] font-medium text-[#0F4C3A] transition-colors hover:text-[#0B3A2C]"
            >
              Open inventory
              <ArrowRight className="h-3.5 w-3.5" />
            </Link>
          )}
        </div>

        {alerts.length === 0 ? (
          <div className="px-5 py-10 text-center">
            <p className="text-[13.5px] font-medium text-[#111315]">
              All products are above their reorder levels.
            </p>
            <p className="mt-1 text-[12.5px] text-[#6B7076]">
              No replenishment actions required right now.
            </p>
          </div>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full min-w-[600px] border-collapse text-left text-[13px]">
              <thead>
                <tr className="border-b border-[#E5E2DC] bg-[#F3F1EC]/60 font-mono text-[10.5px] uppercase tracking-[0.08em] text-[#6B7076]">
                  <th className="px-5 py-2.5 font-medium">SKU</th>
                  <th className="px-4 py-2.5 font-medium">Product</th>
                  <th className="px-4 py-2.5 font-medium">Warehouse</th>
                  <th className="px-4 py-2.5 font-medium">Health</th>
                  <th className="px-4 py-2.5 text-right font-medium">Available</th>
                  <th className="px-4 py-2.5 text-right font-medium">Reorder</th>
                  <th className="px-5 py-2.5 text-right font-medium">Shortfall</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-[#ECEAE4]">
                {alerts.map((a) => {
                  const pct = a.reorderLevel > 0 ? Math.max(8, Math.min(100, Math.round((a.availableQuantity / a.reorderLevel) * 100))) : 0;
                  const critical = pct <= 40;
                  return (
                    <tr key={`${a.warehouseId}-${a.productId}`} className="transition-colors hover:bg-[#FAF9F6]">
                      <td className="px-5 py-3 font-mono text-[11.5px] font-medium text-[#0F4C3A]">
                        {a.productSku}
                      </td>
                      <td className="px-4 py-3 font-medium text-[#111315]">{a.productName}</td>
                      <td className="px-4 py-3">
                        <span className="rounded border border-[#E5E2DC] bg-[#F8F7F4] px-1.5 py-0.5 font-mono text-[10.5px] text-[#4B5056]">
                          {a.warehouseCode}
                        </span>
                      </td>
                      <td className="px-4 py-3">
                        <div className="flex items-center gap-2">
                          <div className="h-1.5 w-16 overflow-hidden rounded-full bg-[#ECEAE4]">
                            <div
                              className={`h-full rounded-full transition-all duration-200 motion-reduce:transition-none ${critical ? 'bg-[#8C2323]' : 'bg-[#B46914]'}`}
                              style={{ width: `${pct}%` }}
                            />
                          </div>
                          <span className="font-mono text-[10.5px] text-[#6B7076] tabular-nums">
                            {pct}%
                          </span>
                        </div>
                      </td>
                      <td className="px-4 py-3 text-right font-mono font-medium text-[#8C2323] tabular-nums">
                        {a.availableQuantity}
                      </td>
                      <td className="px-4 py-3 text-right font-mono text-[#4B5056] tabular-nums">
                        {a.reorderLevel}
                      </td>
                      <td className="px-5 py-3 text-right font-mono font-semibold text-[#8A4B08] tabular-nums">
                        -{a.shortfall}
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        )}
      </section>
    </div>
  );
}
