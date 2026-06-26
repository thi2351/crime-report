import { CrmsLogo } from '@/shared/components/CrmsLogo';

type AuthBrandPanelProps = {
  children?: React.ReactNode;
};

export function AuthBrandPanel({ children }: AuthBrandPanelProps) {
  return (
    <div className="hidden min-h-screen w-[400px] shrink-0 flex-col bg-primary p-12 lg:flex">
      <CrmsLogo variant="light" />

      <div className="flex flex-1 flex-col justify-center pb-6">
        <div className="mb-7 h-0.5 w-6 bg-accent" />
        <h1 className="mb-5 text-[40px] font-bold leading-[1.18] tracking-tight text-white">
          Bảo vệ
          <br />
          cộng đồng,
          <br />
          phục vụ
          <br />
          nhân dân
        </h1>
        <p className="text-[13px] leading-relaxed text-white/40">
          Hệ thống quản lý báo cáo tội phạm
          <br />
          Công an Nhân dân Việt Nam
        </p>
        {children}
      </div>

      <p className="text-[11px] tracking-wide text-white/20">
        © {new Date().getFullYear()} Công an Nhân dân Việt Nam
      </p>
    </div>
  );
}

export function AuthFormPanel({ children }: { children: React.ReactNode }) {
  return (
    <div className="flex min-h-screen flex-1 items-center justify-center bg-card p-8 sm:p-12">
      <div className="w-full max-w-[320px]">{children}</div>
    </div>
  );
}
