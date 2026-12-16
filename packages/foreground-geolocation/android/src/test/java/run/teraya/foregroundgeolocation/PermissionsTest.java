package run.teraya.foregroundgeolocation;

import static org.junit.Assert.assertEquals;

import com.getcapacitor.JSObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

@RunWith(RobolectricTestRunner.class)
public class PermissionsTest {

    private static String read(boolean fine, boolean coarse, String requestState) {
        JSObject o = Payloads.permissions(fine, coarse, requestState);
        return o.getString("location") + "/" + o.getString("accuracy");
    }

    @Test
    public void onlyPreciseIsGranted() {
        assertEquals("granted/precise", read(true, true, "prompt"));
        assertEquals("prompt-with-rationale/approximate", read(false, true, "prompt-with-rationale"));
        assertEquals("denied/approximate", read(false, true, "granted"));
        assertEquals("denied/none", read(false, false, "denied"));
        assertEquals("prompt/none", read(false, false, "prompt"));
    }
}
