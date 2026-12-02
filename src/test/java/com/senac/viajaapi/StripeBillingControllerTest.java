package com.senac.viajaapi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import tools.jackson.databind.ObjectMapper;

class StripeBillingControllerTest {
    @Test
    void findsPaidCheckoutBeyondTheFirstPageAndUpdatesMembership() {
        var memberships = mock(StripeMembershipRepository.class);
        var events = mock(StripeEventRepository.class);
        var users = mock(UserRepository.class);
        var access = mock(TripAccess.class);
        var state = new StripeMembership();
        state.userId = 7L;
        state.reference = "checkout-reference";
        state.status = "pending";
        var user = new User();
        user.setEmail("traveler@example.com");
        when(access.currentUserId()).thenReturn(7L);
        when(users.lockById(7L)).thenReturn(Optional.of(user));
        when(memberships.findById(7L)).thenReturn(Optional.of(state));
        when(memberships.save(any(StripeMembership.class))).thenAnswer(call -> call.getArgument(0));

        var builder = RestClient.builder().baseUrl("https://api.stripe.com");
        var server = MockRestServiceServer.bindTo(builder).build();
        var controller = new StripeBillingController(memberships, events, users, access, new ObjectMapper(),
                "sk_test_secret", "whsec_secret", "plink_link", "price_monthly", "https://example.com/billing/stripe/return");
        ReflectionTestUtils.setField(controller, "stripe", builder.build());
        server.expect(requestTo("https://api.stripe.com/v1/checkout/sessions?payment_link=plink_link&status=complete&limit=100"))
                .andRespond(withSuccess("""
                        {"has_more":true,"data":[{"id":"cs_test_first","client_reference_id":"someone-else"}]}
                        """, MediaType.APPLICATION_JSON));
        server.expect(requestTo("https://api.stripe.com/v1/checkout/sessions?payment_link=plink_link&status=complete&limit=100&starting_after=cs_test_first"))
                .andRespond(withSuccess("""
                        {"has_more":false,"data":[{"id":"cs_test_second","client_reference_id":"checkout-reference","payment_link":"plink_link","mode":"subscription","payment_status":"paid","livemode":false,"customer_details":{"email":"traveler@example.com"},"subscription":"sub_paid","customer":"cus_buyer"}]}
                        """, MediaType.APPLICATION_JSON));
        server.expect(requestTo("https://api.stripe.com/v1/subscriptions/sub_paid?expand%5B%5D=latest_invoice"))
                .andRespond(withSuccess("""
                        {"livemode":false,"customer":"cus_buyer","status":"active","cancel_at_period_end":false,"items":{"data":[{"price":{"id":"price_monthly"},"current_period_end":4102444800}]},"latest_invoice":{"status":"paid","lines":{"data":[{"pricing":{"price_details":{"price":"price_monthly"}},"period":{"end":4102444800}}]}}}
                        """, MediaType.APPLICATION_JSON));

        var response = controller.subscription();

        assertThat(response.premiumActive()).isTrue();
        assertThat(state.subscriptionId).isEqualTo("sub_paid");
        assertThat(state.customerId).isEqualTo("cus_buyer");
        assertThat(state.reference).isNull();
        server.verify();
    }
}
