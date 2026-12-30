/*
 * Copyright 2026 HM Revenue & Customs
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package v1.createTestStateBenefit

import api.connectors.{ConnectorSpec, DownstreamOutcome}
import api.models.domain.{Nino, TaxYear}
import api.models.errors.{DownstreamErrorCode, DownstreamErrors}
import api.models.outcomes.ResponseWrapper
import uk.gov.hmrc.http.StringContextOps
import v1.createTestStateBenefit.fixture.CreateTestStateBenefitFixture.{requestBodyModel, responseModel}
import v1.createTestStateBenefit.model.request.CreateTestStateBenefitRequestData
import v1.createTestStateBenefit.model.response.CreateTestStateBenefitResponse

import scala.concurrent.Future

class CreateTestStateBenefitConnectorSpec extends ConnectorSpec {

  private val nino: Nino       = Nino("AA123456A")
  private val taxYear: TaxYear = TaxYear.fromMtd("2026-27")

  private val requestData: CreateTestStateBenefitRequestData = CreateTestStateBenefitRequestData(
    nino = nino,
    taxYear = taxYear,
    body = requestBodyModel
  )

  "CreateTestStateBenefitConnector" when {
    "receiving a downstream 201 success response" should {
      "return a success response" in new Test {
        val outcome: DownstreamOutcome[CreateTestStateBenefitResponse] = Right(ResponseWrapper(correlationId, responseModel))

        willPost(
          url = url"$baseUrl/test-support/state-benefits/$nino/26-27",
          body = requestBodyModel
        ).returns(Future.successful(outcome))

        val result: DownstreamOutcome[CreateTestStateBenefitResponse] = await(connector.createTestStateBenefit(requestData))

        result shouldBe outcome
      }
    }

    "receiving a downstream error response" should {
      "return an unsuccessful response" in new Test {
        val downstreamErrorResponse: DownstreamErrors                  = DownstreamErrors.single(DownstreamErrorCode("SOME_ERROR"))
        val outcome: DownstreamOutcome[CreateTestStateBenefitResponse] = Left(ResponseWrapper(correlationId, downstreamErrorResponse))

        willPost(
          url = url"$baseUrl/test-support/state-benefits/$nino/26-27",
          body = requestBodyModel
        ).returns(Future.successful(outcome))

        val result: DownstreamOutcome[CreateTestStateBenefitResponse] = await(connector.createTestStateBenefit(requestData))

        result shouldBe outcome
      }
    }
  }

  private trait Test extends StubTest {
    protected val connector: CreateTestStateBenefitConnector = new CreateTestStateBenefitConnector(mockHttpClient, mockAppConfig)
  }

}
