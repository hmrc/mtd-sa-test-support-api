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

import api.models.errors.*
import api.support.IntegrationBaseSpec
import play.api.libs.json.*
import play.api.libs.ws.JsonBodyWritables.writeableOf_JsValue
import play.api.libs.ws.{WSRequest, WSResponse}
import play.api.test.Helpers.*
import v1.createTestStateBenefit.fixture.CreateTestStateBenefitFixture.{downstreamResponseJson, mtdRequestBodyJson, mtdResponseJson}

class CreateTestStateBenefitControllerISpec extends IntegrationBaseSpec {

  private def bodyWith(fields: (String, Json.JsValueWrapper)*): JsValue =
    Json.obj("benefitType" -> "incapacityBenefit", "startDate" -> "2026-08-03") ++ Json.obj(fields*)

  "Calling the 'Create Test State Benefit' endpoint" should {
    "return a 201 status code" when {
      "a valid request is made" in new Test {
        override def setupStubs(): Unit = DownstreamStub.onSuccess(
          method = POST,
          uri = downstreamUri,
          status = CREATED,
          body = downstreamResponseJson
        )

        val response: WSResponse = await(request().post(mtdRequestBodyJson))

        response.status shouldBe CREATED
        response.json shouldBe mtdResponseJson
        response.header("Content-Type") shouldBe Some("application/json")
        response.header("X-CorrelationId").nonEmpty shouldBe true
      }
    }

    "return error according to spec" when {
      def validationErrorTest(requestNino: String,
                              requestTaxYear: String,
                              requestBody: JsValue,
                              expectedStatus: Int,
                              expectedError: MtdError): Unit = {
        s"validation fails with ${expectedError.code} error" in new Test {
          override val nino: String    = requestNino
          override val taxYear: String = requestTaxYear

          val response: WSResponse = await(request().post(requestBody))

          response.status shouldBe expectedStatus
          response.json shouldBe expectedError.asJson
          response.header("Content-Type") shouldBe Some("application/json")
          response.header("X-CorrelationId").nonEmpty shouldBe true
        }
      }

      val validationInput: Seq[(String, String, JsValue, Int, MtdError)] = List(
        ("AA1123A", "2026-27", mtdRequestBodyJson, BAD_REQUEST, NinoFormatError),
        ("AA123456A", "2026", mtdRequestBodyJson, BAD_REQUEST, TaxYearFormatError),
        ("AA123456A", "2026-28", mtdRequestBodyJson, BAD_REQUEST, RuleTaxYearRangeInvalidError),
        ("AA123456A", "2025-26", mtdRequestBodyJson, BAD_REQUEST, RuleTaxYearNotSupportedError),
        ("AA123456A", "2026-27", JsObject.empty, BAD_REQUEST, RuleIncorrectOrEmptyBodyError),
        ("AA123456A", "2026-27", bodyWith("benefitType" -> "notABenefit"), BAD_REQUEST, BenefitTypeFormatError.withPath("/benefitType")),
        ("AA123456A", "2026-27", bodyWith("startDate" -> "2026"), BAD_REQUEST, StartDateFormatError.withPath("/startDate")),
        ("AA123456A", "2026-27", bodyWith("endDate" -> "2026"), BAD_REQUEST, EndDateFormatError.withPath("/endDate")),
        ("AA123456A", "2026-27", bodyWith("amount" -> -1), BAD_REQUEST, ValueFormatError.forPathAndRange("/amount", "0", "99999999999.99")),
        ("AA123456A", "2026-27", bodyWith("endDate" -> "2026-08-02"), BAD_REQUEST, RuleEndBeforeStartDateError),
        ("AA123456A", "2026-27", bodyWith("startDate" -> "2027-04-06"), BAD_REQUEST, RuleStartDateAfterTaxYearEndError.withPath("/startDate")),
        (
          "AA123456A",
          "2026-27",
          bodyWith("startDate" -> "2026-01-01", "endDate" -> "2026-04-05"),
          BAD_REQUEST,
          RuleEndDateBeforeTaxYearStartError.withPath("/endDate")),
        (
          "AA123456A",
          "2026-27",
          bodyWith("benefitType" -> "statePension", "taxPaid" -> 1999.99),
          BAD_REQUEST,
          RuleTaxDeductionNotAllowedError.withPath("/taxPaid"))
      )

      validationInput.foreach(validationErrorTest.tupled)

      def serviceErrorTest(stubErrorStatus: Int, stubErrorCode: String, expectedStatus: Int, expectedError: MtdError): Unit = {
        s"stub returns a code $stubErrorCode error and status $stubErrorStatus" in new Test {
          override def setupStubs(): Unit = DownstreamStub.onError(
            method = POST,
            uri = downstreamUri,
            errorStatus = stubErrorStatus,
            errorBody = downstreamErrorBody(stubErrorCode)
          )

          val response: WSResponse = await(request().post(mtdRequestBodyJson))
          response.json shouldBe expectedError.asJson
          response.status shouldBe expectedStatus
          response.header("X-CorrelationId").nonEmpty shouldBe true
          response.header("Content-Type") shouldBe Some("application/json")
        }
      }

      val serviceInput: Seq[(Int, String, Int, MtdError)] = List(
        (UNPROCESSABLE_ENTITY, "BENEFIT_TYPE_EXISTS", BAD_REQUEST, RuleBenefitTypeExistsError),
        (INTERNAL_SERVER_ERROR, "SERVER_ERROR", INTERNAL_SERVER_ERROR, InternalError)
      )

      serviceInput.foreach(serviceErrorTest.tupled)
    }
  }

  private trait Test {
    val nino: String    = "AA123456A"
    val taxYear: String = "2026-27"

    val downstreamUri: String = s"/test-support/state-benefits/$nino/26-27"

    def setupStubs(): Unit = ()

    def request(): WSRequest = {
      AuthStub.authorised()
      setupStubs()
      buildRequest(s"/state-benefits/$nino/$taxYear")
        .withHttpHeaders(
          (ACCEPT, "application/vnd.hmrc.1.0+json"),
          (AUTHORIZATION, "Bearer 123"),
          ("X-Client-Id", "Abc1Def2Ghi3Jkl4Mno5Pqr6Stu7")
        )
    }

  }

}
