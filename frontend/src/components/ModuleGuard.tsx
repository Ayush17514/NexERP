import type { ReactNode } from 'react';
import { Link } from 'react-router-dom';
import { Blocks, Lock } from 'lucide-react';
import { useAuth } from '../context/AuthContext';

interface ModuleGuardProps {
  moduleCode: string;
  moduleName: string;
  children: ReactNode;
}

export function ModuleGuard({ moduleCode, moduleName, children }: ModuleGuardProps) {
  const { hasModule } = useAuth();

  if (hasModule(moduleCode)) {
    return <>{children}</>;
  }

  return (
    <div className="mx-auto max-w-lg py-16">
      <div className="rounded-xl border border-[#D4D0C7] bg-white p-8 text-center shadow-sm">
        <div className="mx-auto inline-flex h-12 w-12 items-center justify-center rounded-xl bg-[#F3F1EC] text-[#4B5056]">
          <Lock className="h-5 w-5" />
        </div>
        <p className="mt-4 font-mono text-[10.5px] uppercase tracking-[0.14em] text-[#6B7076]">
          Module Disabled
        </p>
        <h1 className="mt-1 font-display text-xl font-semibold tracking-[-0.02em] text-[#111315]">
          {moduleName} is not active
        </h1>
        <p className="mt-2 text-sm leading-relaxed text-[#4B5056]">
          Your organization has not enabled the <strong>{moduleName}</strong> module. Enable it anytime from Modules &amp; Billing to unlock this workspace.
        </p>
        <Link
          to="/app/modules"
          className="mt-6 inline-flex items-center gap-2 rounded-md bg-[#0F4C3A] px-4 py-2.5 text-sm font-semibold text-white transition active:scale-[0.98] hover:bg-[#0B3A2C]"
        >
          <Blocks className="h-4 w-4" />
          Open Modules &amp; Billing
        </Link>
      </div>
    </div>
  );
}
