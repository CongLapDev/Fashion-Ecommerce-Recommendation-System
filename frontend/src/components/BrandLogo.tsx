export function BrandLogo({ subtitle }: { subtitle?: string }) {
  return (
    <span className="brand-logo">
      <img className="brand-logo__image" src="/brand/hcl-fashion-logo.png" alt="" width={1254} height={1254} />
      <span className="brand-logo__text">
        <span className="brand-logo__name">HCL FASHION</span>
        {subtitle && <small className="brand-logo__subtitle">{subtitle}</small>}
      </span>
    </span>
  )
}
