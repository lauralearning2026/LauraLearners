import { ITEMS, grade, studentBank } from "../../../lib/bank";
import { body, fail, json } from "../../../lib/http";

export const dynamic = "force-dynamic";

// Open practice without a code. Nothing here touches the database: answers are checked and forgotten,
// and progress is kept only on the person's own device.
export async function GET() {
  return json(studentBank());
}

export async function POST(req: Request) {
  const b = await body(req);
  const item = ITEMS.get(String(b.itemId));
  if (!item) return fail("That question no longer exists. Start a new set.");
  const picked = Array.isArray(b.pick) ? b.pick.map(Number) : [];
  if (!picked.length) return fail("Choose an answer first.");
  const g = grade(item, picked);
  return json({ correct: g.correct, answer: item.answer, rationales: item.rationales, explanation: item.explanation });
}
