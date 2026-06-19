type PlaceholderPageProps = {
  title: string;
  description: string;
};

export function PlaceholderPage({ title, description }: PlaceholderPageProps) {
  return (
    <div className="mx-auto max-w-2xl px-4 py-8">
      <h1 className="text-2xl font-semibold text-primary">{title}</h1>
      <p className="mt-2 text-muted-foreground">{description}</p>
    </div>
  );
}

export function InternalCasesPlaceholderPage() {
  return (
    <PlaceholderPage
      title="Hàng đợi vụ việc"
      description="Giao diện xử lý vụ việc sẽ được triển khai trong Story 8.9."
    />
  );
}

export function CommanderDashboardPlaceholderPage() {
  return (
    <PlaceholderPage
      title="Bảng điều hành"
      description="Bản đồ nhiệt theo thời gian thực sẽ được triển khai trong Story 9.3."
    />
  );
}
