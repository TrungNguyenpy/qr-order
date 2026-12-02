"use client";

import { ACCESS } from "@/lib/access";
import { AccessGuard } from "@/components/layout/AccessGuard";
import { HandoversPage } from "@/features/shifts/HandoversPage";

export default function ShiftHandoversRoute() {
  return (
    <AccessGuard rule={ACCESS.shifts}>
      <HandoversPage />
    </AccessGuard>
  );
}
