import type { Pulse } from "@/lib/pattern/engine";
import { durationOf } from "@/lib/pattern/wave";

const WIDTH = 560;
const FLOOR = 150;
const TOP = 34;

/** Intensity over time, as the platform receives it. `steps` touch each other, events do not. */
export function Timeline({ pulses, spanMs, shape, label }: {
  pulses: readonly Pulse[];
  spanMs: number;
  shape: "steps" | "events";
  label: string;
}) {
  const x = (ms: number) => (ms / spanMs) * WIDTH;
  const height = (intensity: number) => intensity * (FLOOR - TOP);
  const end = durationOf(pulses);
  const ticks = Array.from({ length: Math.floor(spanMs / 50) + 1 }, (_, i) => i * 50);

  return (
    <svg className="timeline" viewBox={`-2 0 ${WIDTH + 4} 184`} role="img" aria-label={label}>
      {shape === "steps" ? (
        <path
          className="timeline-shape"
          d={`M0 ${FLOOR}${pulses.map((p) => `V${FLOOR - height(p.intensity)}H${x(p.start + p.duration)}`).join("")}V${FLOOR}Z`}
        />
      ) : (
        pulses.map((p) => (
          <rect key={p.start} className="timeline-shape" x={x(p.start) + 1} y={FLOOR - height(p.intensity)} width={x(p.duration) - 2} height={height(p.intensity)} rx="6" />
        ))
      )}
      <path className="timeline-axis" d={`M0 ${FLOOR}H${WIDTH}`} />
      {pulses.filter((p) => p.intensity > 0).map((p) => {
        const middle = x(p.start + p.duration / 2);
        const narrow = p.duration < 20;
        return (
          <text key={p.start} x={narrow ? x(p.start + p.duration) + 6 : middle} y={FLOOR - height(p.intensity) - 8} textAnchor={narrow ? "start" : "middle"}>
            {Math.round(p.intensity * 100)}%{shape === "events" || narrow ? `, ${p.duration} ms` : ""}
          </text>
        );
      })}
      {ticks.map((ms) => (
        <text key={ms} className="timeline-tick" x={x(ms)} y={FLOOR + 24} textAnchor={ms === 0 ? "start" : ms >= spanMs ? "end" : "middle"}>
          {ms}{ms === 0 || ms >= end ? " ms" : ""}
        </text>
      ))}
    </svg>
  );
}
