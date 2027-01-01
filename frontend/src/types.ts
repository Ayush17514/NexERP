export interface TenantInfo {
  id: string;
  name: string;
  slug: string;
  status: 'ACTIVE' | 'SUSPENDED' | 'CLOSED';
}

export interface UserSummary {
  id: string;
  firstName: string;
  lastName?: string | null;
  email: string;
}

export interface AuthResponse {
  accessToken: string;
  tokenType: string;
  expiresIn: number;
  user: UserSummary;
  tenant: TenantInfo;
  roles: string[];
  permissions: string[];
}

export interface AuthenticatedUser {
  userId: string;
  tenantId: string;
  tenantSlug: string;
  email: string;
  roles: string[];
  permissions: string[];
  activeModules?: string[];
  currency?: string;
  emailVerified?: boolean;
}

export interface ModuleCatalogItem {
  code: string;
  name: string;
  description: string;
  monthlyPrice: number;
  core: boolean;
  requiresModule?: string | null;
}

export interface TenantModuleItem extends ModuleCatalogItem {
  enabled: boolean;
}

export interface TenantSubscriptionSummary {
  currency: string;
  estimatedMonthlyTotal: number;
  activeCount: number;
  modules: TenantModuleItem[];
}

export interface UserRecord {
  id: string;
  tenantId: string;
  firstName: string;
  lastName?: string | null;
  email: string;
  status: 'ACTIVE' | 'INACTIVE' | 'LOCKED';
  roles: string[];
  createdAt: string;
}

export interface RoleRecord {
  id: string;
  tenantId: string;
  name: string;
  description?: string | null;
  system: boolean;
  permissions: string[];
}

export interface PermissionRecord {
  id: string;
  code: string;
  module: string;
  description?: string | null;
}

export interface ProductCategory {
  id: string;
  name: string;
  description?: string | null;
  status: 'ACTIVE' | 'INACTIVE';
}

export interface Product {
  id: string;
  categoryId?: string | null;
  categoryName?: string | null;
  sku: string;
  name: string;
  description?: string | null;
  unitOfMeasure: string;
  unitPrice: number;
  reorderLevel: number;
  status: 'ACTIVE' | 'INACTIVE';
}

export interface Warehouse {
  id: string;
  code: string;
  name: string;
  location?: string | null;
  status: 'ACTIVE' | 'INACTIVE';
}

export interface StockBalance {
  id: string;
  warehouseId: string;
  warehouseCode: string;
  warehouseName: string;
  productId: string;
  productSku: string;
  productName: string;
  quantity: number;
  reservedQuantity: number;
  availableQuantity: number;
  reorderLevel: number;
  lowStock: boolean;
}

export interface LowStockAlert {
  warehouseId: string;
  warehouseCode: string;
  warehouseName: string;
  productId: string;
  productSku: string;
  productName: string;
  quantity: number;
  reservedQuantity: number;
  availableQuantity: number;
  reorderLevel: number;
  shortfall: number;
}

export interface Customer {
  id: string;
  code: string;
  name: string;
  email?: string | null;
  phone?: string | null;
  address?: string | null;
  status: 'ACTIVE' | 'INACTIVE';
}

export interface SalesOrderItem {
  id: string;
  productId: string;
  productSku: string;
  productName: string;
  quantity: number;
  unitPrice: number;
  lineTotal: number;
}

export interface SalesOrder {
  id: string;
  orderNumber: string;
  customerId: string;
  customerName: string;
  warehouseId: string;
  warehouseCode: string;
  status: 'DRAFT' | 'PENDING_APPROVAL' | 'APPROVED' | 'INVOICED' | 'CANCELLED';
  totalAmount: number;
  notes?: string | null;
  createdAt: string;
  items: SalesOrderItem[];
}

export interface Payment {
  id: string;
  invoiceId: string;
  amount: number;
  paymentMethod: string;
  referenceNumber?: string | null;
  paidAt: string;
}

export interface Invoice {
  id: string;
  invoiceNumber: string;
  salesOrderId: string;
  orderNumber: string;
  customerId: string;
  customerName: string;
  status: 'ISSUED' | 'PARTIALLY_PAID' | 'PAID' | 'VOID';
  totalAmount: number;
  amountPaid: number;
  balanceDue: number;
  dueDate?: string | null;
  issuedAt: string;
  payments: Payment[];
}
