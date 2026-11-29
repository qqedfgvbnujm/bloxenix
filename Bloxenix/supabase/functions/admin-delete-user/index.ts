import { createClient } from "npm:@supabase/supabase-js@2";

const corsHeaders = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, x-client-info, apikey, content-type",
  "Access-Control-Allow-Methods": "POST, OPTIONS",
};

const json = (body: Record<string, unknown>, status = 200) =>
  new Response(JSON.stringify(body), {
    status,
    headers: { ...corsHeaders, "Content-Type": "application/json" },
  });

Deno.serve(async (request: Request) => {
  if (request.method === "OPTIONS") return new Response("ok", { headers: corsHeaders });
  if (request.method !== "POST") return json({ error: "Method not allowed" }, 405);

  const authorization = request.headers.get("Authorization") ?? "";
  const token = authorization.startsWith("Bearer ") ? authorization.slice(7) : "";
  if (!token) return json({ error: "Authentication required" }, 401);

  const supabaseUrl = Deno.env.get("SUPABASE_URL");
  const serviceRoleKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY");
  if (!supabaseUrl || !serviceRoleKey) return json({ error: "Server configuration is incomplete" }, 500);

  const admin = createClient(supabaseUrl, serviceRoleKey, {
    auth: { autoRefreshToken: false, persistSession: false },
  });
  const { data: { user: actor }, error: authError } = await admin.auth.getUser(token);
  if (authError || !actor) return json({ error: "Invalid or expired session" }, 401);

  let targetUserId = "";
  try {
    const body = await request.json();
    targetUserId = typeof body.target_user_id === "string" ? body.target_user_id : "";
  } catch {
    return json({ error: "Invalid request body" }, 400);
  }
  if (!/^[0-9a-f]{8}-[0-9a-f]{4}-[1-8][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/i.test(targetUserId)) {
    return json({ error: "Invalid target user ID" }, 400);
  }
  if (targetUserId === actor.id) return json({ error: "You cannot delete your own account from user management" }, 400);

  const { data: actorProfile, error: actorProfileError } = await admin
    .from("users").select("nickname,isAdmin").eq("id", actor.id).maybeSingle();
  if (actorProfileError || actorProfile?.isAdmin !== true) return json({ error: "Admin privileges required" }, 403);

  const { data: targetProfile, error: targetError } = await admin
    .from("users").select("username,nickname,isAdmin").eq("id", targetUserId).maybeSingle();
  if (targetError || !targetProfile) return json({ error: "Target account was not found" }, 404);
  if (targetProfile.isAdmin === true) return json({ error: "Admin accounts cannot be deleted from this panel" }, 403);

  const { data: logEntry, error: logError } = await admin
    .from("admin_action_logs")
    .insert({
      actor_id: actor.id,
      actor_nickname: actorProfile.nickname || "Admin",
      actor_role: "Admin",
      action_type: "account_delete",
      target_id: targetUserId,
      title: "Deleted account · " + (targetProfile.username || targetUserId),
      old_values: { username: targetProfile.username || "", nickname: targetProfile.nickname || "" },
      new_values: {},
      reversible: false,
    })
    .select("id")
    .single();
  if (logError || !logEntry) return json({ error: "Could not record the admin action" }, 500);

  const { error: deleteError } = await admin.auth.admin.deleteUser(targetUserId);
  if (deleteError) {
    await admin.from("admin_action_logs").delete().eq("id", logEntry.id);
    return json({ error: "Account deletion failed" }, 500);
  }

  return json({ success: true });
});
