package uz.m1.core

import org.junit.Assert.*
import org.junit.Test

class SettleTest {
    private fun win(id: Int, x: Float, y: Float, z: Float = -.55f, w: Float = .20f, h: Float = .30f) = SpaceWindow(id, w, h, Pose(Vec3(x, y, z)))
    @Test fun `yaqin oynaga jipslashadi va tekislanadi`() {
        val a = win(1, 0f, 0f); val b = win(2, .235f, .03f, -.60f); val p = Settle.place(b, listOf(a, b), Pose.IDENTITY)!!
        assertEquals(.20f + Settle.GAP, p.pos.x, .001f); assertEquals(0f, p.pos.y, .001f); assertEquals(-.55f, p.pos.z, .001f)
    }
    @Test fun `past-balandi ham, chetlari ham`() {
        val a = win(1, 0f, 0f); val c = win(3, .045f, -.28f, w = .10f, h = .20f); val p = Settle.place(c, listOf(a), Pose.IDENTITY)!!
        assertEquals(.05f, p.pos.x, .001f); assertEquals(-(.15f + .10f + Settle.GAP), p.pos.y, .001f)
    }
    @Test fun `uzoqdagi oyna joyida qoladi, faqat foydalanuvchiga qaraydi`() {
        val cam = Pose(Vec3(.1f, 0f, .2f), Quat.axis(Vec3(0f, 1f, 0f), .4f)); val b = SpaceWindow(2, .2f, .3f, cam * Pose(Vec3(.4f, .1f, -.6f))); val p = Settle.place(b, listOf(win(1, -.5f, 0f)), cam)!!
        assertEquals(0f, (p.pos - b.pose.pos).length(), .001f); assertTrue(p.rot.rotate(Vec3(0f, 0f, 1f)).dot((cam.pos - p.pos).normalized()) > .999f)
        assertNull(Settle.place(SpaceWindow(3, .2f, .3f, Pose(Vec3(0f, 0f, -.5f), Quat.axis(Vec3(0f, 1f, 0f), 1.2f))), emptyList(), Pose.IDENTITY))
    }
}
