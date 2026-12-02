"use client";

import { ACCESS } from "@/lib/access";
import { AccessGuard } from "@/components/layout/AccessGuard";
import { SchedulePage } from "@/features/shifts/SchedulePage";

export default function ShiftsRoute() {
  return (
    <AccessGuard rule={ACCESS.shifts}>
      <SchedulePage />
    </AccessGuard>
  );
}
