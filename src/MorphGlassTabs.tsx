import {
  useCallback,
  useEffect,
  useLayoutEffect,
  useRef,
  useState,
  type PointerEvent as ReactPointerEvent,
  type ReactNode,
} from "react";

export interface MorphTabOption<T extends string> {
  id: T;
  label: ReactNode;
  title?: string;
}

interface LensRect {
  left: number;
  top: number;
  width: number;
  height: number;
}

interface MorphGlassTabsProps<T extends string> {
  options: readonly MorphTabOption<T>[];
  value: T;
  onChange: (next: T) => void;
  className?: string;
  itemClassName?: string;
  stretchY?: number;
}

/**
 * Horizontal segmented bar with a draggable, spring-morphing 3D liquid glass lens.
 */
export function MorphGlassTabs<T extends string>({
  options,
  value,
  onChange,
  className = "",
  itemClassName = "",
  stretchY = 1.24,
}: MorphGlassTabsProps<T>) {
  const trackRef = useRef<HTMLDivElement>(null);
  const morphTimerRef = useRef<number | null>(null);
  const skipClickIdRef = useRef<string | null>(null);
  const dragStateRef = useRef<{
    active: boolean;
    pointerId: number;
    startX: number;
    grabOffsetX: number;
    moved: boolean;
  } | null>(null);

  const [lens, setLens] = useState<LensRect | null>(null);
  const [morphing, setMorphing] = useState(false);
  const [dragging, setDragging] = useState(false);
  const prevValueRef = useRef<T>(value);

  const measureOption = useCallback((id: T): LensRect | null => {
    const track = trackRef.current;
    if (!track) return null;
    const nodes = track.querySelectorAll<HTMLButtonElement>("[data-morph-id]");
    for (const btn of nodes) {
      if (btn.dataset.morphId === id) {
        return {
          left: btn.offsetLeft,
          top: btn.offsetTop,
          width: btn.offsetWidth,
          height: btn.offsetHeight,
        };
      }
    }
    return null;
  }, []);

  const triggerMorphPulse = useCallback(() => {
    setMorphing(true);
    if (morphTimerRef.current !== null) {
      window.clearTimeout(morphTimerRef.current);
    }
    morphTimerRef.current = window.setTimeout(() => {
      setMorphing(false);
      morphTimerRef.current = null;
    }, 340);
  }, []);

  useLayoutEffect(() => {
    if (dragging) return;
    const rect = measureOption(value);
    setLens(rect);
    if (!rect) return;
    if (prevValueRef.current !== value) {
      prevValueRef.current = value;
      triggerMorphPulse();
    }
  }, [value, options, dragging, measureOption, triggerMorphPulse]);

  useEffect(() => {
    const track = trackRef.current;
    if (!track || typeof ResizeObserver === "undefined") return;
    const ro = new ResizeObserver(() => {
      if (dragStateRef.current?.active && dragStateRef.current.moved) return;
      const rect = measureOption(value);
      if (rect) setLens(rect);
    });
    ro.observe(track);
    return () => {
      ro.disconnect();
    };
  }, [value, measureOption]);

  useEffect(() => {
    return () => {
      if (morphTimerRef.current !== null) {
        window.clearTimeout(morphTimerRef.current);
      }
    };
  }, []);

  const optionAtClientX = useCallback((clientX: number): { id: T; rect: LensRect } | null => {
    const track = trackRef.current;
    if (!track) return null;
    const trackBox = track.getBoundingClientRect();
    const relX = clientX - trackBox.left;
    const nodes = Array.from(track.querySelectorAll<HTMLButtonElement>("[data-morph-id]"));
    if (nodes.length === 0) return null;
    for (const btn of nodes) {
      if (relX >= btn.offsetLeft && relX <= btn.offsetLeft + btn.offsetWidth) {
        return {
          id: (btn.dataset.morphId ?? "") as T,
          rect: {
            left: btn.offsetLeft,
            top: btn.offsetTop,
            width: btn.offsetWidth,
            height: btn.offsetHeight,
          },
        };
      }
    }
    let best = nodes[0];
    let bestDist = Number.POSITIVE_INFINITY;
    for (const btn of nodes) {
      const mid = btn.offsetLeft + btn.offsetWidth / 2;
      const dist = Math.abs(relX - mid);
      if (dist < bestDist) {
        bestDist = dist;
        best = btn;
      }
    }
    return {
      id: (best.dataset.morphId ?? "") as T,
      rect: {
        left: best.offsetLeft,
        top: best.offsetTop,
        width: best.offsetWidth,
        height: best.offsetHeight,
      },
    };
  }, []);

  const handlePointerDown = (e: ReactPointerEvent<HTMLDivElement>) => {
    if (e.button !== 0) return;
    const track = trackRef.current;
    if (!track) return;
    const hit = optionAtClientX(e.clientX);
    if (!hit) return;
    const trackBox = track.getBoundingClientRect();
    const relX = e.clientX - trackBox.left;
    const grabOffset = lens ? Math.max(8, Math.min(lens.width - 8, relX - lens.left)) : hit.rect.width / 2;
    dragStateRef.current = {
      active: true,
      pointerId: e.pointerId,
      startX: e.clientX,
      grabOffsetX: grabOffset,
      moved: false,
    };
  };

  const handlePointerMove = (e: ReactPointerEvent<HTMLDivElement>) => {
    const drag = dragStateRef.current;
    const track = trackRef.current;
    if (!drag?.active || !track) return;

    if (!drag.moved) {
      if (Math.abs(e.clientX - drag.startX) <= 6) return;
      drag.moved = true;
      setDragging(true);
      setMorphing(true);
      try {
        if (!e.currentTarget.hasPointerCapture(drag.pointerId)) {
          e.currentTarget.setPointerCapture(drag.pointerId);
        }
      } catch {
        // Ignore capture errors on synthetic pointers
      }
    }

    const trackBox = track.getBoundingClientRect();
    const nodes = Array.from(track.querySelectorAll<HTMLButtonElement>("[data-morph-id]"));
    if (nodes.length === 0) return;
    const first = nodes[0];
    const last = nodes[nodes.length - 1];
    const activeW = lens?.width ?? first.offsetWidth;
    const minLeft = first.offsetLeft;
    const maxLeft = Math.max(minLeft, last.offsetLeft + last.offsetWidth - activeW);
    const rawLeft = e.clientX - trackBox.left - drag.grabOffsetX;
    const clampedLeft = Math.max(minLeft, Math.min(maxLeft, rawLeft));

    const hit = optionAtClientX(e.clientX);
    const nextWidth = hit ? hit.rect.width : activeW;
    const nextTop = hit ? hit.rect.top : lens?.top ?? first.offsetTop;
    const nextHeight = hit ? hit.rect.height : lens?.height ?? first.offsetHeight;

    setLens({
      left: clampedLeft,
      top: nextTop,
      width: nextWidth,
      height: nextHeight,
    });

    if (hit && hit.id !== value) {
      prevValueRef.current = hit.id;
      onChange(hit.id);
    }
  };

  const finishDrag = (e: ReactPointerEvent<HTMLDivElement>) => {
    const drag = dragStateRef.current;
    if (!drag?.active) return;
    try {
      if (e.currentTarget.hasPointerCapture(drag.pointerId)) {
        e.currentTarget.releasePointerCapture(drag.pointerId);
      }
    } catch {
      // Ignore release errors
    }
    const wasDragging = drag.moved;
    dragStateRef.current = null;
    if (wasDragging) {
      setDragging(false);
      const settled = measureOption(value);
      if (settled) setLens(settled);
      triggerMorphPulse();
      return;
    }

    if (e.type === "pointerup") {
      const hit = optionAtClientX(e.clientX);
      if (hit && hit.id !== value) {
        skipClickIdRef.current = hit.id;
        onChange(hit.id);
      }
    }
  };

  return (
    <div
      ref={trackRef}
      className={`morph-track ${className}`}
      onPointerDown={handlePointerDown}
      onPointerMove={handlePointerMove}
      onPointerUp={finishDrag}
      onPointerCancel={finishDrag}
    >
      {lens && (
        <div
          aria-hidden="true"
          className={`morph-glass-lens ${morphing ? "is-morphing" : ""} ${dragging ? "is-dragging" : ""}`}
          style={{
            left: `${lens.left}px`,
            top: `${lens.top}px`,
            width: `${lens.width}px`,
            height: `${lens.height}px`,
            ["--morph-sy" as string]: String(stretchY),
          }}
        />
      )}
      {options.map((opt) => {
        const isActive = opt.id === value;
        return (
          <button
            key={opt.id}
            type="button"
            data-morph-id={opt.id}
            title={opt.title}
            className={`morph-tab ${itemClassName} ${isActive ? "active" : ""}`}
            onClick={() => {
              if (skipClickIdRef.current === opt.id) {
                skipClickIdRef.current = null;
                return;
              }
              skipClickIdRef.current = null;
              if (opt.id !== value) {
                onChange(opt.id);
              }
            }}
          >
            <span className="morph-tab-label">{opt.label}</span>
          </button>
        );
      })}
    </div>
  );
}

interface MorphSidebarScopeProps {
  activeKey: string;
  children: ReactNode;
}

/**
 * Wraps the vertical sidebar navigation items so active selection glides a 3D crystal lens.
 */
export function MorphSidebarScope({ activeKey, children }: MorphSidebarScopeProps) {
  const scopeRef = useRef<HTMLDivElement>(null);
  const morphTimerRef = useRef<number | null>(null);
  const prevKeyRef = useRef<string>(activeKey);
  const [lens, setLens] = useState<LensRect | null>(null);
  const [morphing, setMorphing] = useState(false);

  const measureActive = useCallback((): LensRect | null => {
    const scope = scopeRef.current;
    if (!scope) return null;
    const active = scope.querySelector<HTMLElement>(".sidebar-item.active");
    if (!active) return null;
    const scopeBox = scope.getBoundingClientRect();
    const itemBox = active.getBoundingClientRect();
    return {
      left: itemBox.left - scopeBox.left + scope.scrollLeft,
      top: itemBox.top - scopeBox.top + scope.scrollTop,
      width: itemBox.width,
      height: itemBox.height,
    };
  }, []);

  useLayoutEffect(() => {
    const rect = measureActive();
    setLens(rect);
    if (prevKeyRef.current !== activeKey) {
      prevKeyRef.current = activeKey;
      if (rect) {
        setMorphing(true);
        if (morphTimerRef.current !== null) {
          window.clearTimeout(morphTimerRef.current);
        }
        morphTimerRef.current = window.setTimeout(() => {
          setMorphing(false);
          morphTimerRef.current = null;
        }, 360);
      }
    }
  }, [activeKey, children, measureActive]);

  useEffect(() => {
    const scope = scopeRef.current;
    if (!scope || typeof ResizeObserver === "undefined") return;
    const ro = new ResizeObserver(() => {
      setLens(measureActive());
    });
    ro.observe(scope);
    return () => {
      ro.disconnect();
      if (morphTimerRef.current !== null) {
        window.clearTimeout(morphTimerRef.current);
      }
    };
  }, [measureActive]);

  return (
    <div ref={scopeRef} className="sidebar-morph-scope">
      {lens && (
        <div
          aria-hidden="true"
          className={`morph-glass-lens morph-vertical ${morphing ? "is-morphing" : ""}`}
          style={{
            left: `${lens.left}px`,
            top: `${lens.top}px`,
            width: `${lens.width}px`,
            height: `${lens.height}px`,
          }}
        />
      )}
      {children}
    </div>
  );
}
