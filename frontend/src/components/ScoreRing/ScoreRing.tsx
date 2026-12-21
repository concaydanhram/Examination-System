interface ScoreRingProps {
  percentage?: number;
  /** Alias supported for ExamPage (Module 3) compatibility. */
  pct?: number;
  size?: number;
  strokeWidth?: number;
  label?: string;
  sublabel?: string;
}

export function ScoreRing({
  percentage,
  pct,
  size = 112,
  strokeWidth = 10,
  label,
  sublabel,
}: ScoreRingProps) {
  const clamped = Math.max(0, Math.min(100, percentage ?? pct ?? 0));
  const radius = (size - strokeWidth) / 2;
  const circumference = 2 * Math.PI * radius;
  const offset = circumference - (clamped / 100) * circumference;

  const color =
    clamped >= 85
      ? '#16a34a'
      : clamped >= 70
        ? '#0284c7'
        : clamped >= 55
          ? '#d97706'
          : clamped >= 40
            ? '#ea580c'
            : '#dc2626';

  return (
    <div className="relative inline-flex items-center justify-center" style={{ width: size, height: size }}>
      <svg width={size} height={size} className="-rotate-90">
        <circle
          cx={size / 2}
          cy={size / 2}
          r={radius}
          fill="none"
          stroke="currentColor"
          strokeOpacity={0.12}
          strokeWidth={strokeWidth}
        />
        <circle
          cx={size / 2}
          cy={size / 2}
          r={radius}
          fill="none"
          stroke={color}
          strokeWidth={strokeWidth}
          strokeLinecap="round"
          strokeDasharray={circumference}
          strokeDashoffset={offset}
          style={{ transition: 'stroke-dashoffset 0.6s ease' }}
        />
      </svg>
      <div className="absolute inset-0 flex flex-col items-center justify-center text-center">
        <span className="font-display text-lg font-bold leading-none text-foreground">
          {label ?? `${Math.round(clamped)}%`}
        </span>
        {sublabel && (
          <span className="mt-1 text-[10px] font-medium uppercase tracking-wide text-muted">
            {sublabel}
          </span>
        )}
      </div>
    </div>
  );
}

export default ScoreRing;
