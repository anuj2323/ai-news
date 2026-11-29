import type { Metadata } from "next";
import SavedList from "@/components/SavedList";

export const metadata: Metadata = { title: "Saved" };

export default function SavedPage() {
  return (
    <>
      <section className="pt-8">
        <h1 className="font-serif text-3xl font-bold sm:text-4xl">Saved</h1>
        <p className="mt-2 text-body">Stories you saved, kept only in this browser.</p>
      </section>
      <SavedList />
    </>
  );
}
